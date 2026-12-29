package com.example.um_ecocommute.reporting;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;

import com.example.um_ecocommute.EcoCommuteApplication;
import com.example.um_ecocommute.auth.AuthRepository;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.MetadataChanges;
import com.google.firebase.firestore.Query;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

public class AdminReportsFragment extends Fragment {

    private AuthRepository accounts;
    private FirebaseAuth.AuthStateListener authListener;
    private ListenerRegistration roleListener;
    private ListenerRegistration summaryListener;

    private TextView status;
    private TextView reportStatus;
    private TextView periodDescription;

    private LinearLayout adminPanel;
    private LinearLayout cards;

    private MaterialButton weekButton;
    private MaterialButton monthButton;
    private MaterialButton allButton;

    private int generation;
    private int summaryGeneration;
    private boolean adminVerified;

    private MobilitySummary.Period period =
            MobilitySummary.Period.WEEK;

    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            ViewGroup parent,
            Bundle state) {

        if (state != null) {
            try {
                period = MobilitySummary.Period.valueOf(
                        state.getString("reportPeriod", "WEEK")
                );
            } catch (IllegalArgumentException ignored) {
                period = MobilitySummary.Period.WEEK;
            }
        }

        ScrollView scroll = new ScrollView(requireContext());
        scroll.setFillViewport(true);

        LinearLayout root = column();
        root.setPadding(dp(24), dp(24), dp(24), dp(24));

        scroll.addView(
                root,
                new ScrollView.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                )
        );

        root.addView(label("Admin reporting", 24));

        status = label("Checking access...", 14);
        status.setAccessibilityLiveRegion(
                View.ACCESSIBILITY_LIVE_REGION_POLITE
        );
        status.setPadding(0, dp(16), 0, dp(16));
        root.addView(status);

        adminPanel = column();
        adminPanel.setVisibility(View.GONE);
        root.addView(adminPanel);

        MaterialButton retry = button("Check access / refresh");
        retry.setOnClickListener(v -> checkAccess());
        root.addView(retry);

        MaterialButton back = button("Back");
        back.setOnClickListener(v ->
                requireActivity()
                        .getOnBackPressedDispatcher()
                        .onBackPressed()
        );
        root.addView(back);

        accounts = ((EcoCommuteApplication)
                requireActivity().getApplication()).repository();

        return scroll;
    }

    @Override
    public void onStart() {
        super.onStart();

        if (accounts == null) {
            deny("Firebase is not configured. Check your build variant.");
            return;
        }

        authListener = auth -> checkAccess();
        accounts.auth.addAuthStateListener(authListener);
    }

    private void checkAccess() {
        stopRoleListener();
        deny("Checking administrator role with the server...");

        if (status == null) return;

        if (accounts == null) {
            deny("Firebase is not configured.");
            return;
        }

        final String uid = accounts.auth.getUid();

        if (uid == null) {
            deny("Please sign in through Accounts first.");
            return;
        }

        final int request = generation;

        roleListener = accounts.profile(uid)
                .addSnapshotListener(
                        MetadataChanges.INCLUDE,
                        (snapshot, error) -> {

                            if (!current(request, uid)) return;

                            if (error != null) {
                                deny(
                                        "Could not verify access. "
                                                + "Check your connection and try again."
                                );
                                return;
                            }

                            if (snapshot == null
                                    || snapshot.getMetadata().isFromCache()
                                    || snapshot.getMetadata().hasPendingWrites()) {

                                deny(
                                        "Waiting for server verification. "
                                                + "Keep the Firebase emulator running."
                                );
                                return;
                            }

                            if (!snapshot.exists()
                                    || !"admin".equals(
                                    snapshot.getString("role"))) {

                                deny(
                                        "Access denied. "
                                                + "This page is for administrators only."
                                );
                                return;
                            }

                            status.setText(
                                    "Administrator access verified."
                            );

                            if (!adminVerified) {
                                adminVerified = true;
                                buildReports();
                                loadPeriod(request, uid);
                            }
                        }
                );
    }

    private void buildReports() {
        adminPanel.removeAllViews();
        adminPanel.addView(label("Reporting period", 16));

        LinearLayout choices =
                new LinearLayout(requireContext());
        choices.setOrientation(LinearLayout.HORIZONTAL);

        weekButton = button("This week");
        monthButton = button("This month");
        allButton = button("All");

        weekButton.setCheckable(true);
        monthButton.setCheckable(true);
        allButton.setCheckable(true);

        weekButton.setOnClickListener(v ->
                select(MobilitySummary.Period.WEEK));

        monthButton.setOnClickListener(v ->
                select(MobilitySummary.Period.MONTH));

        allButton.setOnClickListener(v ->
                select(MobilitySummary.Period.ALL));

        choices.addView(
                weekButton,
                new LinearLayout.LayoutParams(0, -2, 1)
        );
        choices.addView(
                monthButton,
                new LinearLayout.LayoutParams(0, -2, 1)
        );
        choices.addView(
                allButton,
                new LinearLayout.LayoutParams(0, -2, 1)
        );

        adminPanel.addView(choices);

        periodDescription = label("", 13);
        adminPanel.addView(periodDescription);

        adminPanel.addView(
                label(
                        "Totals exclude groups with fewer than 5 trips.",
                        14
                )
        );

        reportStatus = label(
                "Loading published summaries...",
                14
        );
        reportStatus.setPadding(0, dp(16), 0, dp(16));
        reportStatus.setAccessibilityLiveRegion(
                View.ACCESSIBILITY_LIVE_REGION_POLITE
        );
        adminPanel.addView(reportStatus);

        cards = column();
        adminPanel.addView(cards);

        adminPanel.addView(
                label(
                        "Totals use published weekly reports. "
                                + "CO₂e reflects available estimates.",
                        13
                )
        );

        adminPanel.setVisibility(View.VISIBLE);
        updateSelection();
    }

    private void select(MobilitySummary.Period selected) {
        if (!adminVerified
                || accounts == null
                || accounts.auth.getUid() == null) {
            return;
        }

        period = selected;
        updateSelection();
        loadPeriod(generation, accounts.auth.getUid());
    }

    private void updateSelection() {
        if (weekButton == null) return;

        weekButton.setChecked(
                period == MobilitySummary.Period.WEEK
        );
        monthButton.setChecked(
                period == MobilitySummary.Period.MONTH
        );
        allButton.setChecked(
                period == MobilitySummary.Period.ALL
        );
    }

    private void loadPeriod(int request, String uid) {
        stopSummaryListener();

        if (!current(request, uid)
                || !adminVerified
                || reportStatus == null) {
            return;
        }

        final int summaryRequest = summaryGeneration;
        final MobilitySummary.Period selected = period;

        final long[] range = MobilitySummary.bounds(
                selected,
                System.currentTimeMillis()
        );

        cards.removeAllViews();
        reportStatus.setText("Loading published summaries...");

        if (selected == MobilitySummary.Period.WEEK) {
            periodDescription.setText(
                    "Week of "
                            + utc(new Date(range[0]), "dd MMM yyyy")
                            + " (UTC)"
            );
        } else if (selected == MobilitySummary.Period.MONTH) {
            periodDescription.setText(
                    "Weeks starting in "
                            + utc(new Date(range[0]), "MMMM yyyy")
                            + " (UTC). Whole weekly totals; "
                            + "not exact calendar-month trip totals."
            );
        } else {
            periodDescription.setText(
                    "All published weeks through the current UTC week."
            );
        }

        Query query = FirebaseFirestore
                .getInstance(accounts.auth.getApp())
                .collection("mobilitySummaries");

        if (selected == MobilitySummary.Period.WEEK) {
            query = query.whereEqualTo(
                    "periodStart",
                    new Timestamp(new Date(range[0]))
            );
        } else {
            if (selected == MobilitySummary.Period.MONTH) {
                query = query.whereGreaterThanOrEqualTo(
                        "periodStart",
                        new Timestamp(new Date(range[0]))
                );
            }

            query = query.whereLessThan(
                    "periodStart",
                    new Timestamp(new Date(range[1]))
            );
        }

        summaryListener = query.addSnapshotListener(
                MetadataChanges.INCLUDE,
                (snapshot, error) -> {

                    if (!current(request, uid)
                            || !adminVerified
                            || reportStatus == null
                            || summaryRequest != summaryGeneration
                            || period != selected) {
                        return;
                    }

                    cards.removeAllViews();

                    if (error != null) {
                        reportStatus.setText(
                                "Unable to load reports. "
                                        + "Check your connection and reporting "
                                        + "permissions, then refresh."
                        );
                        return;
                    }

                    if (snapshot == null
                            || snapshot.getMetadata().isFromCache()
                            || snapshot.getMetadata().hasPendingWrites()) {

                        reportStatus.setText(
                                "Waiting for reports from the server..."
                        );
                        return;
                    }

                    if (snapshot.isEmpty()) {
                        reportStatus.setText(
                                "No published weekly summaries "
                                        + "for this period."
                        );
                        return;
                    }

                    List<MobilitySummary> rows =
                            new ArrayList<>();

                    Set<String> seen = new HashSet<>();

                    Date oldestPublication = null;
                    Map<String, MobilitySummary> totals;

                    try {
                        for (DocumentSnapshot doc
                                : snapshot.getDocuments()) {

                            Timestamp start =
                                    doc.getTimestamp("periodStart");
                            Timestamp end =
                                    doc.getTimestamp("periodEnd");
                            Timestamp generated =
                                    doc.getTimestamp("generatedAt");

                            if (start == null
                                    || end == null
                                    || generated == null) {

                                throw new IllegalArgumentException(
                                        "Missing publication dates"
                                );
                            }

                            long startMillis =
                                    start.toDate().getTime();

                            MobilitySummary.validateWeek(
                                    startMillis,
                                    end.toDate().getTime()
                            );

                            if (startMillis < range[0]
                                    || startMillis >= range[1]) {

                                throw new IllegalArgumentException(
                                        "Summary outside selected period"
                                );
                            }

                            MobilitySummary row =
                                    MobilitySummary.parse(
                                            doc.getString("mode"),
                                            doc.get("suppressed"),
                                            doc.get("tripCount"),
                                            doc.get("totalDistanceKm"),
                                            doc.get("totalCo2eKg")
                                    );

                            String key =
                                    startMillis + ":" + row.mode;

                            if (!seen.add(key)) {
                                throw new IllegalArgumentException(
                                        "Duplicate week and mode"
                                );
                            }

                            rows.add(row);

                            Date publication =
                                    generated.toDate();

                            if (oldestPublication == null
                                    || publication.before(
                                    oldestPublication)) {

                                oldestPublication = publication;
                            }
                        }

                        totals = MobilitySummary.aggregate(rows);

                    } catch (RuntimeException malformed) {
                        reportStatus.setText(
                                "Published reports could not be displayed. "
                                        + "Please refresh or contact "
                                        + "the administrator."
                        );
                        return;
                    }

                    for (String mode : MobilitySummary.MODES) {
                        MobilitySummary total =
                                totals.get(mode);

                        if (total != null) {
                            addCard(total);
                        }
                    }

                    reportStatus.setText(
                            "Oldest publication: "
                                    + utc(
                                    oldestPublication,
                                    "dd MMM yyyy HH:mm 'UTC'"
                            )
                    );
                }
        );
    }

    private void addCard(MobilitySummary row) {
        LinearLayout card = column();
        card.setPadding(
                dp(16), dp(12), dp(16), dp(12)
        );

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(-1, -2);

        params.setMargins(0, 0, 0, dp(12));
        cards.addView(card, params);

        card.addView(label(row.label(), 20));

        if (row.suppressed) {
            card.addView(label("Suppressed", 16));

            card.addView(
                    label(
                            "No figures can be shown for this mode "
                                    + "in the selected period.",
                            13
                    )
            );
        } else {
            card.addView(
                    label(
                            String.format(
                                    Locale.ENGLISH,
                                    "Trips: %,d",
                                    row.tripCount()
                            ),
                            16
                    )
            );

            card.addView(
                    label(
                            String.format(
                                    Locale.ENGLISH,
                                    "Total distance: %,.2f km",
                                    row.distanceKm()
                            ),
                            16
                    )
            );

            card.addView(
                    label(
                            String.format(
                                    Locale.ENGLISH,
                                    "Reported CO₂e: %,.3f kg",
                                    row.co2eKg()
                            ),
                            16
                    )
            );

            if (row.hasOmittedGroups) {
                card.addView(
                        label(
                                "Some small weekly groups are excluded.",
                                13
                        )
                );
            }
        }
    }

    private boolean current(int request, String uid) {
        return request == generation
                && status != null
                && accounts != null
                && uid.equals(accounts.auth.getUid())
                && isAdded();
    }

    private void deny(String message) {
        adminVerified = false;
        stopSummaryListener();

        if (adminPanel != null) {
            adminPanel.removeAllViews();
            adminPanel.setVisibility(View.GONE);
        }

        cards = null;
        reportStatus = null;
        periodDescription = null;

        weekButton = null;
        monthButton = null;
        allButton = null;

        if (status != null) {
            status.setText(message);
        }
    }

    private void stopRoleListener() {
        generation++;

        if (roleListener != null) {
            roleListener.remove();
            roleListener = null;
        }
    }

    private void stopSummaryListener() {
        summaryGeneration++;

        if (summaryListener != null) {
            summaryListener.remove();
            summaryListener = null;
        }
    }

    private int dp(int value) {
        return Math.round(
                value * getResources()
                        .getDisplayMetrics().density
        );
    }

    private LinearLayout column() {
        LinearLayout view =
                new LinearLayout(requireContext());

        view.setOrientation(LinearLayout.VERTICAL);

        view.setLayoutParams(
                new LinearLayout.LayoutParams(-1, -2)
        );

        return view;
    }

    private TextView label(String text, int size) {
        TextView view = new TextView(requireContext());

        view.setText(text);
        view.setTextSize(size);
        view.setPadding(0, dp(4), 0, dp(4));

        return view;
    }

    private MaterialButton button(String text) {
        MaterialButton view =
                new MaterialButton(requireContext());

        view.setText(text);
        view.setTextSize(12);
        view.setMinHeight(dp(48));

        return view;
    }

    private static String utc(Date date, String pattern) {
        SimpleDateFormat format =
                new SimpleDateFormat(
                        pattern,
                        Locale.ENGLISH
                );

        format.setTimeZone(TimeZone.getTimeZone("UTC"));

        return format.format(date);
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle state) {
        state.putString("reportPeriod", period.name());
        super.onSaveInstanceState(state);
    }

    @Override
    public void onStop() {
        if (accounts != null && authListener != null) {
            accounts.auth.removeAuthStateListener(authListener);
            authListener = null;
        }

        stopRoleListener();
        deny("Checking access...");

        super.onStop();
    }

    @Override
    public void onDestroyView() {
        stopRoleListener();
        stopSummaryListener();

        status = null;
        reportStatus = null;
        periodDescription = null;
        cards = null;
        adminPanel = null;
        weekButton = null;
        monthButton = null;
        allButton = null;

        super.onDestroyView();
    }
}