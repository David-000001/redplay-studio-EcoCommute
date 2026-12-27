package com.example.um_ecocommute.history;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.um_ecocommute.EcoCommuteApplication;
import com.example.um_ecocommute.MainActivity;
import com.example.um_ecocommute.auth.AuthRepository;
import com.example.um_ecocommute.databinding.FragmentJourneyHistoryBinding;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.Source;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

public class HistoryFragment extends Fragment {

    private FragmentJourneyHistoryBinding b;
    private AuthRepository accounts;
    private FirebaseAuth.AuthStateListener authListener;
    private String currentUid;
    private HistoryAdapter adapter;

    private final List<HistoryAdapter.JourneyRow> allRows =
            new ArrayList<>();

    private final String[] modeLabels = {
            "All modes", "Walk", "Bicycle", "Bus", "Train",
            "Car", "Motorcycle", "Carpool"
    };

    private final String[] modeValues = {
            "", "walk", "bicycle", "bus", "train",
            "car", "motorcycle", "rideshare"
    };

    private final String[] periodLabels = {
            "This week", "This month", "All"
    };

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {

        b = FragmentJourneyHistoryBinding.inflate(
                inflater, container, false
        );

        adapter = new HistoryAdapter();

        b.historyRecycler.setLayoutManager(
                new LinearLayoutManager(requireContext())
        );

        b.historyRecycler.setAdapter(adapter);

        adapter.setOnJourneyClickListener(this::openJourneyForEdit);

        ArrayAdapter<String> modeAdapter = new ArrayAdapter<>(
                requireContext(),
                android.R.layout.simple_spinner_item,
                modeLabels
        );

        modeAdapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        b.modeSpinner.setAdapter(modeAdapter);

        ArrayAdapter<String> periodAdapter = new ArrayAdapter<>(
                requireContext(),
                android.R.layout.simple_spinner_item,
                periodLabels
        );

        periodAdapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        b.periodSpinner.setAdapter(periodAdapter);
        b.periodSpinner.setSelection(2);

        AdapterView.OnItemSelectedListener filterListener =
                new AdapterView.OnItemSelectedListener() {

                    @Override
                    public void onItemSelected(
                            AdapterView<?> parent,
                            View view,
                            int position,
                            long id) {
                        applyFilters();
                    }

                    @Override
                    public void onNothingSelected(AdapterView<?> parent) {
                        applyFilters();
                    }
                };

        b.modeSpinner.setOnItemSelectedListener(filterListener);
        b.periodSpinner.setOnItemSelectedListener(filterListener);

        b.clearFiltersButton.setOnClickListener(v -> clearFilters());
        b.viewTrendsButton.setOnClickListener(v -> ((MainActivity) requireActivity()).navigate("/trends"));

        b.backButton.setOnClickListener(v ->
                requireActivity()
                        .getOnBackPressedDispatcher()
                        .onBackPressed()
        );

        return b.getRoot();
    }

    private void openJourneyForEdit(String tripId) {
        if (tripId == null || tripId.trim().isEmpty()) return;

        ((MainActivity) requireActivity()).openJourneyForEdit(tripId);
    }

    @Override
    public void onStart() {
        super.onStart();

        accounts = ((EcoCommuteApplication)
                requireActivity().getApplication()).repository();

        if (accounts == null) {
            showMessage("Firebase is not configured.");
            return;
        }

        authListener = auth -> {

            String uid = auth.getUid();

            if (uid == null) {
                currentUid = null;
                allRows.clear();
                adapter.submitRows(new ArrayList<>());
                showMessage("Please sign in to view your journey history.");
                setLoading(false);
                return;
            }

            currentUid = uid;
            allRows.clear();
            adapter.submitRows(new ArrayList<>());

            loadJourneys(auth);
        };

        accounts.auth.addAuthStateListener(authListener);
    }

    private void loadJourneys(FirebaseAuth auth) {

        if (b == null || currentUid == null) return;

        setLoading(true);
        showMessage("Loading your journeys...");

        String requestedUid = currentUid;

        FirebaseFirestore.getInstance(auth.getApp())
                .collection("users")
                .document(requestedUid)
                .collection("trips")
                .orderBy("tripDate", Query.Direction.DESCENDING)
                .get(Source.SERVER)
                .addOnCompleteListener(task -> {

                    if (b == null ||
                            !requestedUid.equals(currentUid)) return;

                    setLoading(false);

                    if (!task.isSuccessful()) {
                        Exception error = task.getException();

                        showMessage(
                                "Could not load journeys. "
                                        + (error == null ? "" :
                                        error.getLocalizedMessage())
                        );
                        return;
                    }

                    allRows.clear();

                    for (DocumentSnapshot doc :
                            task.getResult().getDocuments()) {

                        Date tripDate = doc.getDate("tripDate");
                        String mode = doc.getString("mode");

                        Number distanceNumber =
                                (Number) doc.get("distanceKm");

                        if (tripDate == null ||
                                mode == null ||
                                distanceNumber == null) continue;

                        Number co2Number =
                                (Number) doc.get("co2eKg");

                        Double co2e = co2Number == null
                                ? null
                                : co2Number.doubleValue();

                        allRows.add(
                                new HistoryAdapter.JourneyRow(
                                        doc.getId(),
                                        tripDate,
                                        mode,
                                        distanceNumber.doubleValue(),
                                        doc.getString("estimateStatus"),
                                        co2e,
                                        doc.getString("note")
                                )
                        );
                    }

                    applyFilters();
                });
    }

    private void clearFilters() {
        if (b == null) return;

        b.modeSpinner.setSelection(0);
        b.periodSpinner.setSelection(2);
        applyFilters();
    }

    private Long getPeriodStart() {

        if (b == null) return null;

        int position = b.periodSpinner.getSelectedItemPosition();
        Calendar calendar = Calendar.getInstance();

        if (position == 0) {
            calendar.set(
                    Calendar.DAY_OF_WEEK,
                    calendar.getFirstDayOfWeek()
            );
        } else if (position == 1) {
            calendar.set(Calendar.DAY_OF_MONTH, 1);
        } else {
            return null;
        }

        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);

        return calendar.getTimeInMillis();
    }

    private void applyFilters() {

        if (b == null || adapter == null) return;

        int modePosition = b.modeSpinner.getSelectedItemPosition();

        String selectedMode =
                modePosition >= 0 && modePosition < modeValues.length
                        ? modeValues[modePosition]
                        : "";

        Long periodStart = getPeriodStart();

        List<HistoryAdapter.JourneyRow> filtered =
                new ArrayList<>();

        long now = System.currentTimeMillis();

        for (HistoryAdapter.JourneyRow row : allRows) {

            long tripMillis = row.tripDate.getTime();

            if (!selectedMode.isEmpty()
                    && !selectedMode.equals(row.mode)) continue;

            if (periodStart != null && tripMillis < periodStart) continue;

            if (tripMillis > now) continue;

            filtered.add(row);
        }

        adapter.submitRows(filtered);

        if (allRows.isEmpty()) {
            showMessage("No journeys saved yet. Add a journey first.");
        } else if (filtered.isEmpty()) {
            showMessage("No journeys match these filters.");
        } else {
            showMessage(filtered.size() + " journey(s) found.");
        }
    }

    private void setLoading(boolean loading) {

        if (b == null) return;

        b.loadingProgress.setVisibility(
                loading ? View.VISIBLE : View.GONE
        );

        b.modeSpinner.setEnabled(!loading);
        b.periodSpinner.setEnabled(!loading);
        b.clearFiltersButton.setEnabled(!loading);
    }

    private void showMessage(String message) {
        if (b != null) b.statusText.setText(message);
    }

    @Override
    public void onStop() {

        if (accounts != null && authListener != null) {
            accounts.auth.removeAuthStateListener(authListener);
            authListener = null;
        }

        super.onStop();
    }

    @Override
    public void onDestroyView() {
        b = null;
        adapter = null;
        super.onDestroyView();
    }
}
