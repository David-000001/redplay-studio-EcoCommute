
package com.example.um_ecocommute.history;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.um_ecocommute.EcoCommuteApplication;
import com.example.um_ecocommute.auth.AuthRepository;
import com.example.um_ecocommute.databinding.FragmentJourneyHistoryBinding;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.Source;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class HistoryFragment extends Fragment {

    private FragmentJourneyHistoryBinding b;
    private AuthRepository accounts;
    private FirebaseAuth.AuthStateListener authListener;
    private String currentUid;

    private final List<HistoryAdapter.JourneyRow> allRows =
            new ArrayList<>();

    private HistoryAdapter adapter;

    private Long fromDateMillis = null;
    private Long toDateMillis = null;

    private final String[] modeLabels = {
            "All modes", "Walk", "Bicycle", "Bus", "Train",
            "Car", "Motorcycle", "Carpool"
    };

    private final String[] modeValues = {
            "", "walk", "bicycle", "bus", "train",
            "car", "motorcycle", "rideshare"
    };

    private final SimpleDateFormat dateFormat =
            new SimpleDateFormat("dd MMM yyyy", Locale.getDefault());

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
        b.historyRecycler.setAdapter(adapter);

        // Transport mode filter
        ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(
                requireContext(),
                android.R.layout.simple_spinner_item,
                modeLabels
        );

        spinnerAdapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        b.modeSpinner.setAdapter(spinnerAdapter);

        b.modeSpinner.setOnItemSelectedListener(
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
                    public void onNothingSelected(
                            AdapterView<?> parent) {
                        applyFilters();
                    }
                }
        );

        // Date filters
        b.fromDateButton.setOnClickListener(
                v -> chooseDate(true)
        );

        b.toDateButton.setOnClickListener(
                v -> chooseDate(false)
        );

        // Clear filters
        b.clearFiltersButton.setOnClickListener(
                v -> clearFilters()
        );

        // Back button
        b.backButton.setOnClickListener(v ->
                requireActivity()
                        .getOnBackPressedDispatcher()
                        .onBackPressed()
        );

        // Restore selected dates
        if (savedInstanceState != null) {
            if (savedInstanceState.containsKey("fromDate")) {
                fromDateMillis =
                        savedInstanceState.getLong("fromDate");
            }

            if (savedInstanceState.containsKey("toDate")) {
                toDateMillis =
                        savedInstanceState.getLong("toDate");
            }
        }

        updateDateButtonLabels();

        return b.getRoot();
    }

    @Override
    public void onStart() {
        super.onStart();

        accounts = ((EcoCommuteApplication)
                requireActivity().getApplication()).repository();

        if (accounts == null) {
            showMessage(
                    "Firebase is not configured. Please check the build configuration."
            );
            return;
        }

        authListener = auth -> {

            String uid = auth.getUid();

            if (uid == null) {
                currentUid = null;
                allRows.clear();
                adapter.submitRows(new ArrayList<>());

                showMessage(
                        "Please sign in to view your journey history."
                );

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

    // Load journeys belonging to the signed-in user
    private void loadJourneys(FirebaseAuth auth) {

        if (b == null || currentUid == null) {
            return;
        }

        setLoading(true);
        b.statusText.setText("Loading your journeys...");

        String requestedUid = currentUid;

        FirebaseFirestore.getInstance(auth.getApp())
                .collection("users")
                .document(requestedUid)
                .collection("trips")
                .orderBy(
                        "tripDate",
                        Query.Direction.DESCENDING
                )
                .get(Source.SERVER)
                .addOnCompleteListener(task -> {

                    if (b == null ||
                            !requestedUid.equals(currentUid)) {
                        return;
                    }

                    setLoading(false);

                    if (!task.isSuccessful()) {

                        Exception error = task.getException();

                        showMessage(
                                "Could not load your journeys. Check your connection."
                                        + (error == null ? "" :
                                        "\n" + error.getLocalizedMessage())
                        );

                        return;
                    }

                    allRows.clear();

                    for (DocumentSnapshot doc :
                            task.getResult().getDocuments()) {

                        Date tripDate =
                                doc.getDate("tripDate");

                        String mode =
                                doc.getString("mode");

                        Double distance =
                                doc.getDouble("distanceKm");

                        if (tripDate == null ||
                                mode == null ||
                                distance == null) {
                            continue;
                        }

                        String estimateStatus =
                                doc.getString("estimateStatus");

                        Double co2e =
                                doc.getDouble("co2eKg");

                        String note =
                                doc.getString("note");

                        allRows.add(
                                new HistoryAdapter.JourneyRow(
                                        tripDate,
                                        mode,
                                        distance,
                                        estimateStatus,
                                        co2e,
                                        note
                                )
                        );
                    }

                    applyFilters();
                });
    }

    // Open date picker
    private void chooseDate(boolean chooseFromDate) {

        Calendar initial = Calendar.getInstance();

        Long current = chooseFromDate
                ? fromDateMillis : toDateMillis;

        if (current != null) {
            initial.setTimeInMillis(current);
        }

        DatePickerDialog picker = new DatePickerDialog(
                requireContext(),

                (view, year, month, dayOfMonth) -> {

                    Calendar chosen = Calendar.getInstance();
                    chosen.clear();

                    chosen.set(year, month, dayOfMonth);

                    long chosenMillis =
                            chosen.getTimeInMillis();

                    if (chooseFromDate) {

                        if (toDateMillis != null &&
                                chosenMillis > toDateMillis) {

                            Toast.makeText(
                                    requireContext(),
                                    "Start date cannot be after end date.",
                                    Toast.LENGTH_SHORT
                            ).show();

                            return;
                        }

                        fromDateMillis = chosenMillis;

                    } else {

                        if (fromDateMillis != null &&
                                chosenMillis < fromDateMillis) {

                            Toast.makeText(
                                    requireContext(),
                                    "End date cannot be before start date.",
                                    Toast.LENGTH_SHORT
                            ).show();

                            return;
                        }

                        toDateMillis = chosenMillis;
                    }

                    updateDateButtonLabels();
                    applyFilters();
                },

                initial.get(Calendar.YEAR),
                initial.get(Calendar.MONTH),
                initial.get(Calendar.DAY_OF_MONTH)
        );

        picker.getDatePicker().setMaxDate(
                System.currentTimeMillis()
        );

        picker.show();
    }

    // Clear all filters
    private void clearFilters() {

        fromDateMillis = null;
        toDateMillis = null;

        b.modeSpinner.setSelection(0);

        updateDateButtonLabels();
        applyFilters();
    }

    // Update date button text
    private void updateDateButtonLabels() {

        if (b == null) return;

        b.fromDateButton.setText(
                fromDateMillis == null
                        ? "From date"
                        : "From: " + dateFormat.format(
                        new Date(fromDateMillis)
                )
        );

        b.toDateButton.setText(
                toDateMillis == null
                        ? "To date"
                        : "To: " + dateFormat.format(
                        new Date(toDateMillis)
                )
        );
    }

    // Apply transport and date filters
    private void applyFilters() {

        if (b == null) return;

        int position =
                b.modeSpinner.getSelectedItemPosition();

        String selectedMode =
                position >= 0 && position < modeValues.length
                        ? modeValues[position] : "";

        List<HistoryAdapter.JourneyRow> filtered =
                new ArrayList<>();

        for (HistoryAdapter.JourneyRow row : allRows) {

            long tripMillis = row.tripDate.getTime();

            if (!selectedMode.isEmpty() &&
                    !selectedMode.equals(row.mode)) {
                continue;
            }

            if (fromDateMillis != null &&
                    tripMillis < fromDateMillis) {
                continue;
            }

            if (toDateMillis != null) {

                Calendar endExclusive =
                        Calendar.getInstance();

                endExclusive.setTimeInMillis(toDateMillis);

                endExclusive.add(
                        Calendar.DAY_OF_MONTH, 1
                );

                if (tripMillis >=
                        endExclusive.getTimeInMillis()) {
                    continue;
                }
            }

            filtered.add(row);
        }

        adapter.submitRows(filtered);

        if (allRows.isEmpty()) {

            showMessage(
                    "No journeys saved yet. Add a journey first."
            );

        } else if (filtered.isEmpty()) {

            showMessage(
                    "No journeys match these filters. Try clearing your filters."
            );

        } else {

            b.statusText.setText(
                    filtered.size() + " journey"
                            + (filtered.size() == 1
                            ? "" : "ies") + " found."
            );
        }
    }

    private void setLoading(boolean loading) {

        if (b == null) return;

        b.loadingProgress.setVisibility(
                loading ? View.VISIBLE : View.GONE
        );

        b.fromDateButton.setEnabled(!loading);
        b.toDateButton.setEnabled(!loading);
        b.modeSpinner.setEnabled(!loading);
        b.clearFiltersButton.setEnabled(!loading);
    }

    private void showMessage(String message) {

        if (b != null) {
            b.statusText.setText(message);
        }
    }

    @Override
    public void onSaveInstanceState(
            @NonNull Bundle outState) {

        if (fromDateMillis != null) {
            outState.putLong("fromDate", fromDateMillis);
        }

        if (toDateMillis != null) {
            outState.putLong("toDate", toDateMillis);
        }

        super.onSaveInstanceState(outState);
    }

    @Override
    public void onStop() {

        if (accounts != null && authListener != null) {
            accounts.auth.removeAuthStateListener(authListener);
        }

        super.onStop();
    }

    @Override
    public void onDestroyView() {

        b = null;

        super.onDestroyView();
    }
}

