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
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/** #16: verified admin access and published weekly summaries. No direct trip access. */
public class AdminReportsFragment extends Fragment {
    private AuthRepository accounts;
    private FirebaseAuth.AuthStateListener authListener;
    private ListenerRegistration roleListener, summaryListener;
    private TextView status, reportStatus;
    private LinearLayout adminPanel, cards;
    private int generation, summaryGeneration;
    private boolean adminVerified;

    @Override public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup parent, Bundle state) {
        ScrollView scroll = new ScrollView(requireContext());
        scroll.setFillViewport(true);
        LinearLayout root = column();
        root.setPadding(dp(24), dp(24), dp(24), dp(24));
        scroll.addView(root, new ScrollView.LayoutParams(-1, -2));
        root.addView(label("Admin reporting", 24));
        status = label("Checking access...", 14);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        status.setPadding(0, dp(16), 0, dp(16));
        root.addView(status);
        adminPanel = column();
        adminPanel.setVisibility(View.GONE);
        root.addView(adminPanel);
        MaterialButton retry = button("Check access / refresh");
        retry.setOnClickListener(v -> checkAccess());
        root.addView(retry);
        MaterialButton back = button("Back");
        back.setOnClickListener(v -> requireActivity().getOnBackPressedDispatcher().onBackPressed());
        root.addView(back);
        accounts = ((EcoCommuteApplication) requireActivity().getApplication()).repository();
        return scroll;
    }

    @Override public void onStart() {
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
        if (accounts == null) { deny("Firebase is not configured."); return; }
        final String uid = accounts.auth.getUid();
        if (uid == null) { deny("Please sign in through Accounts first."); return; }
        final int request = generation;
        roleListener = accounts.profile(uid)
                .addSnapshotListener(MetadataChanges.INCLUDE, (snapshot, error) -> {
                    if (!current(request, uid)) return;
                    if (error != null) {
                        deny("Could not verify access. Check your connection and try again.");
                        return;
                    }
                    if (snapshot == null || snapshot.getMetadata().isFromCache()
                            || snapshot.getMetadata().hasPendingWrites()) {
                        deny("Waiting for server verification. Keep the Firebase emulator running.");
                        return;
                    }
                    if (!snapshot.exists() || !"admin".equals(snapshot.getString("role"))) {
                        deny("Access denied. This page is for administrators only.");
                        return;
                    }
                    status.setText("Administrator access verified.");
                    if (!adminVerified) {
                        adminVerified = true;
                        buildReports();
                        listenToWeek(request, uid);
                    }
                });
    }

    private void buildReports() {
        adminPanel.removeAllViews();
        adminPanel.addView(label("Reporting period", 16));
        LinearLayout periods = new LinearLayout(requireContext());
        periods.setOrientation(LinearLayout.HORIZONTAL);
        MaterialButton week = button("This week");
        week.setCheckable(true);
        week.setChecked(true);
        week.setOnClickListener(v -> {
            week.setChecked(true);
            if (adminVerified && accounts.auth.getUid() != null) {
                listenToWeek(generation, accounts.auth.getUid());
            }
        });
        MaterialButton month = button("This month");
        MaterialButton all = button("All");
        // PR #35 supplies weekly summaries only. Do not relabel them as monthly totals.
        month.setEnabled(false);
        all.setEnabled(false);
        periods.addView(week, new LinearLayout.LayoutParams(0, -2, 1));
        periods.addView(month, new LinearLayout.LayoutParams(0, -2, 1));
        periods.addView(all, new LinearLayout.LayoutParams(0, -2, 1));
        adminPanel.addView(periods);
        adminPanel.addView(label("Monthly and all-time reports are not available yet.", 13));
        reportStatus = label("Loading published summaries...", 14);
        reportStatus.setPadding(0, dp(16), 0, dp(16));
        reportStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        adminPanel.addView(reportStatus);
        cards = column();
        adminPanel.addView(cards);
        adminPanel.addView(label("Small groups are suppressed for privacy. CO₂e totals reflect the estimates available in published reports.", 13));
        adminPanel.setVisibility(View.VISIBLE);
    }

    private void listenToWeek(int request, String uid) {
        stopSummaryListener();
        if (!current(request, uid) || !adminVerified || reportStatus == null) return;
        final int summaryRequest = summaryGeneration;
        cards.removeAllViews();
        reportStatus.setText("Loading published summaries...");
        final long weekStart = MobilitySummary.utcWeekStart(System.currentTimeMillis());
        // Reuse the configured Firebase app. Only mobilitySummaries is queried.
        summaryListener = FirebaseFirestore.getInstance(accounts.auth.getApp())
                .collection("mobilitySummaries")
                .whereEqualTo("periodStart", new Timestamp(new Date(weekStart)))
                .addSnapshotListener(MetadataChanges.INCLUDE, (snapshot, error) -> {
                    if (!current(request, uid) || !adminVerified || reportStatus == null
                            || summaryRequest != summaryGeneration) return;
                    cards.removeAllViews();
                    if (error != null) {
                        reportStatus.setText("Unable to load reports. Check your connection and reporting permissions, then refresh.");
                        return;
                    }
                    if (snapshot == null || snapshot.getMetadata().isFromCache()
                            || snapshot.getMetadata().hasPendingWrites()) {
                        reportStatus.setText("Waiting for reports from the server...");
                        return;
                    }
                    if (snapshot.isEmpty()) {
                        reportStatus.setText("No published summaries for this week (UTC).");
                        return;
                    }
                    Map<String, MobilitySummary> rows = new HashMap<>();
                    Date oldestPublication = null;
                    try {
                        for (DocumentSnapshot doc : snapshot.getDocuments()) {
                            Timestamp start = doc.getTimestamp("periodStart");
                            Timestamp end = doc.getTimestamp("periodEnd");
                            Timestamp published = doc.getTimestamp("generatedAt");
                            long nextWeek = weekStart + 7L * 24 * 60 * 60 * 1000;
                            if (start == null || start.toDate().getTime() != weekStart
                                    || end == null || end.toDate().getTime() < weekStart
                                    || end.toDate().getTime() >= nextWeek || published == null) {
                                throw new IllegalArgumentException("Invalid reporting period");
                            }
                            MobilitySummary row = MobilitySummary.parse(doc.getString("mode"),
                                    doc.get("suppressed"), doc.get("tripCount"),
                                    doc.get("totalDistanceKm"), doc.get("totalCo2eKg"));
                            if (rows.put(row.mode, row) != null) {
                                throw new IllegalArgumentException("Duplicate mode summaries");
                            }
                            Date time = published.toDate();
                            if (oldestPublication == null || time.before(oldestPublication)) {
                                oldestPublication = time;
                            }
                        }
                    } catch (RuntimeException malformed) {
                        reportStatus.setText("Published reports could not be displayed. Please refresh or contact the administrator.");
                        return;
                    }
                    for (String mode : MobilitySummary.MODES) {
                        MobilitySummary row = rows.get(mode);
                        if (row != null) addCard(row);
                    }
                    reportStatus.setText("Week of " + utc(new Date(weekStart), "dd MMM yyyy")
                            + " (UTC)\nOldest publication: " + utc(oldestPublication, "dd MMM yyyy HH:mm 'UTC'"));
                });
    }

    private void addCard(MobilitySummary row) {
        LinearLayout card = column();
        card.setPadding(dp(16), dp(12), dp(16), dp(12));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, 0, 0, dp(12));
        cards.addView(card, params);
        card.addView(label(row.label(), 20));
        if (row.suppressed) {
            card.addView(label("Suppressed", 16));
            card.addView(label("Not enough trips to publish this group's figures.", 13));
        } else {
            card.addView(label(String.format(Locale.ENGLISH, "Trips: %,d", row.tripCount()), 16));
            card.addView(label(String.format(Locale.ENGLISH, "Total distance: %,.2f km", row.distanceKm()), 16));
            card.addView(label(String.format(Locale.ENGLISH, "Reported CO₂e: %,.3f kg", row.co2eKg()), 16));
        }
    }

    private boolean current(int request, String uid) {
        return request == generation && status != null && accounts != null
                && uid.equals(accounts.auth.getUid()) && isAdded();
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
        if (status != null) status.setText(message);
    }
    private void stopRoleListener() {
        generation++;
        if (roleListener != null) { roleListener.remove(); roleListener = null; }
    }
    private void stopSummaryListener() {
        summaryGeneration++;
        if (summaryListener != null) { summaryListener.remove(); summaryListener = null; }
    }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private LinearLayout column() {
        LinearLayout view = new LinearLayout(requireContext());
        view.setOrientation(LinearLayout.VERTICAL);
        view.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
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
        MaterialButton view = new MaterialButton(requireContext());
        view.setText(text);
        view.setTextSize(12);
        view.setMinHeight(dp(48));
        return view;
    }
    private static String utc(Date date, String pattern) {
        SimpleDateFormat format = new SimpleDateFormat(pattern, Locale.ENGLISH);
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        return format.format(date);
    }
    @Override public void onStop() {
        if (accounts != null && authListener != null) {
            accounts.auth.removeAuthStateListener(authListener);
            authListener = null;
        }
        stopRoleListener();
        deny("Checking access...");
        super.onStop();
    }
    @Override public void onDestroyView() {
        stopRoleListener();
        stopSummaryListener();
        status = null;
        reportStatus = null;
        cards = null;
        adminPanel = null;
        super.onDestroyView();
    }
}
