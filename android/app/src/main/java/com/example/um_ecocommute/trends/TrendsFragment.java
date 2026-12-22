package com.example.um_ecocommute.trends;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import com.example.um_ecocommute.EcoCommuteApplication;
import com.example.um_ecocommute.R;
import com.example.um_ecocommute.auth.AuthRepository;
import com.example.um_ecocommute.databinding.FragmentTrendsBinding;
import com.example.um_ecocommute.databinding.ItemTrendRowBinding;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Screen fragment displaying personal commute distance & emissions trends (FR-09 / Issue #13).
 * Subscribes to real-time Firestore trip updates so edits and deletes recompute totals exactly once.
 */
public class TrendsFragment extends Fragment {

    private static final String KEY_SHOW_BY_MODE = "key_show_by_mode";

    private FragmentTrendsBinding b;
    private AuthRepository accounts;
    private FirebaseAuth.AuthStateListener authListener;
    private ListenerRegistration tripsListener;
    private TrendsSummary currentSummary;
    private boolean showByMode = true;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null) {
            showByMode = savedInstanceState.getBoolean(KEY_SHOW_BY_MODE, true);
        }
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup parent, Bundle state) {
        b = FragmentTrendsBinding.inflate(inflater, parent, false);

        if (showByMode) {
            b.groupChipGroup.check(R.id.chip_by_mode);
        } else {
            b.groupChipGroup.check(R.id.chip_by_week);
        }

        b.groupChipGroup.setOnCheckedStateChangeListener((group, checkedIds) -> {
            showByMode = checkedIds.contains(R.id.chip_by_mode);
            renderTrendsList();
        });

        b.back.setOnClickListener(v -> {
            if (isAdded() && getActivity() != null) {
                requireActivity().getOnBackPressedDispatcher().onBackPressed();
            }
        });

        return b.getRoot();
    }

    @Override
    public void onStart() {
        super.onStart();
        accounts = ((EcoCommuteApplication) requireActivity().getApplication()).repository();
        if (accounts == null) {
            showMessage("Firebase is not configured.");
            return;
        }

        authListener = auth -> {
            String uid = auth.getUid();
            if (uid == null) {
                detachTripsListener();
                currentSummary = null;
                renderEmptyState("Sign in to view your personal commute trends.");
                return;
            }
            listenToTrips(auth, uid);
        };
        accounts.auth.addAuthStateListener(authListener);
    }

    private void listenToTrips(FirebaseAuth auth, String uid) {
        detachTripsListener();
        setLoading(true);

        tripsListener = FirebaseFirestore.getInstance(auth.getApp())
                .collection("users")
                .document(uid)
                .collection("trips")
                .orderBy("tripDate", Query.Direction.DESCENDING)
                .addSnapshotListener((querySnapshot, error) -> {
                    if (!isAdded() || b == null) return;
                    setLoading(false);

                    if (error != null) {
                        showMessage("Could not load trends: " + error.getLocalizedMessage());
                        return;
                    }

                    if (querySnapshot == null || querySnapshot.isEmpty()) {
                        currentSummary = new TrendsSummary(0, 0.0, 0.0, null, null);
                        renderEmptyState("No saved journeys found. Log a trip to view trends!");
                        return;
                    }

                    List<TripRecord> records = new ArrayList<>();
                    for (DocumentSnapshot doc : querySnapshot.getDocuments()) {
                        Date tripDate = doc.getDate("tripDate");
                        String mode = doc.getString("mode");
                        Number distance = (Number) doc.get("distanceKm");
                        if (tripDate == null || mode == null || distance == null) continue;

                        String status = doc.getString("estimateStatus");
                        Number co2 = (Number) doc.get("co2eKg");
                        Double co2Val = co2 == null ? null : co2.doubleValue();

                        records.add(new TripRecord(
                                doc.getId(), tripDate, mode, distance.doubleValue(), status, co2Val
                        ));
                    }

                    // Recomputing from scratch ensures edits and deletes update totals exactly once
                    currentSummary = TrendCalculator.calculate(records);
                    renderSummaryHeader();
                    renderTrendsList();
                });
    }

    private void renderSummaryHeader() {
        if (!isAdded() || b == null || currentSummary == null) return;
        b.totalDistanceText.setText(currentSummary.getFormattedTotalDistance());
        b.totalEmissionsText.setText(currentSummary.getFormattedTotalCo2e());
        b.avgIntensityText.setText("Average Intensity: " + currentSummary.getFormattedAvgIntensity());
        b.statusText.setText(String.format(Locale.ENGLISH,
                "Summarizing %d trip(s) across %d mode(s) & %d week(s).",
                currentSummary.getTotalTrips(),
                currentSummary.getModeTrends().size(),
                currentSummary.getWeeklyTrends().size()));
    }

    private void renderTrendsList() {
        if (!isAdded() || b == null || currentSummary == null || getContext() == null) return;
        b.trendsContainer.removeAllViews();

        List<TrendItem> items = showByMode ? currentSummary.getModeTrends() : currentSummary.getWeeklyTrends();
        if (items.isEmpty()) {
            renderEmptyState("No trend data available for this view.");
            return;
        }

        LayoutInflater inflater = LayoutInflater.from(requireContext());
        double maxDistance = 0.001;
        for (TrendItem item : items) {
            if (item.getDistanceKm() > maxDistance) {
                maxDistance = item.getDistanceKm();
            }
        }

        for (TrendItem item : items) {
            ItemTrendRowBinding rowBinding = ItemTrendRowBinding.inflate(inflater, b.trendsContainer, false);
            rowBinding.trendItemTitle.setText(item.getLabel());
            rowBinding.trendItemDistance.setText(item.getFormattedDistance());

            String detailStr = String.format(Locale.ENGLISH, "%d trip(s) · %s (%.1f%% share)",
                    item.getTripCount(), item.getFormattedCo2e(), item.getDistancePercentage());
            rowBinding.trendItemDetails.setText(detailStr);

            int progress = (int) Math.round((item.getDistanceKm() / maxDistance) * 100.0);
            rowBinding.trendItemProgress.setProgress(Math.max(5, progress));

            b.trendsContainer.addView(rowBinding.getRoot());
        }
    }

    private void renderEmptyState(String message) {
        if (!isAdded() || b == null) return;
        b.totalDistanceText.setText("0.00 km");
        b.totalEmissionsText.setText("0.000 kg CO₂e");
        b.avgIntensityText.setText("Average Intensity: 0.000 kg/km");
        b.statusText.setText(message);
        b.trendsContainer.removeAllViews();
    }

    private void setLoading(boolean loading) {
        if (!isAdded() || b == null) return;
        b.loadingProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    private void showMessage(String message) {
        if (isAdded() && b != null) b.statusText.setText(message);
    }

    private void detachTripsListener() {
        if (tripsListener != null) {
            tripsListener.remove();
            tripsListener = null;
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(KEY_SHOW_BY_MODE, showByMode);
    }

    @Override
    public void onStop() {
        detachTripsListener();
        if (accounts != null && authListener != null) {
            accounts.auth.removeAuthStateListener(authListener);
            authListener = null;
        }
        super.onStop();
    }

    @Override
    public void onDestroyView() {
        detachTripsListener();
        b = null;
        super.onDestroyView();
    }
}
