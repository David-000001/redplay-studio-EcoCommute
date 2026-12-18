package com.example.um_ecocommute.emissions;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import com.example.um_ecocommute.databinding.FragmentEmissionsComparisonBinding;
import com.example.um_ecocommute.databinding.ItemModeComparisonBinding;
import com.example.um_ecocommute.journeys.JourneyValidation;

import java.util.List;
import java.util.Locale;

/**
 * Screen fragment for comparing greenhouse gas emissions across all campus transport modes at equal distance.
 * Fulfilling acceptance criteria for Issue #12 (Riptanto Athaillah Zacky Putra).
 */
public class EmissionsComparisonFragment extends Fragment {

    private static final String ARG_DISTANCE = "arg_distance";
    private FragmentEmissionsComparisonBinding b;
    private double currentDistance = 5.0;

    public static EmissionsComparisonFragment newInstance(double distanceKm) {
        EmissionsComparisonFragment fragment = new EmissionsComparisonFragment();
        Bundle args = new Bundle();
        args.putDouble(ARG_DISTANCE, distanceKm > 0 ? distanceKm : 5.0);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null) {
            currentDistance = savedInstanceState.getDouble(ARG_DISTANCE, 5.0);
        } else if (getArguments() != null && getArguments().containsKey(ARG_DISTANCE)) {
            currentDistance = getArguments().getDouble(ARG_DISTANCE, 5.0);
        }
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup parent, Bundle state) {
        b = FragmentEmissionsComparisonBinding.inflate(inflater, parent, false);

        String initialDistanceStr = formatDistance(currentDistance);
        b.distanceInput.setText(initialDistanceStr);
        b.methodologyNote.setText(EmissionsCalculator.METHODOLOGY_NOTE);

        b.distanceInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                updateComparison();
            }
        });

        b.back.setOnClickListener(v -> {
            if (isAdded() && getActivity() != null) {
                requireActivity().getOnBackPressedDispatcher().onBackPressed();
            }
        });

        updateComparison();
        return b.getRoot();
    }

    private void updateComparison() {
        if (!isAdded() || b == null || getContext() == null) return;
        b.distanceLayout.setError(null);
        String text = b.distanceInput.getText() == null ? "" : b.distanceInput.getText().toString().trim();
        double km = 0;
        try {
            km = JourneyValidation.distance(text);
        } catch (IllegalArgumentException e) {
            b.distanceLayout.setError(e.getMessage());
            b.comparisonHeader.setText("Enter a valid distance to compare modes");
            b.comparisonListContainer.removeAllViews();
            return;
        }

        currentDistance = km;
        b.comparisonHeader.setText(String.format(Locale.ENGLISH, "Same-Distance Mode Breakdown (%s km)", formatDistance(km)));
        b.comparisonListContainer.removeAllViews();

        List<ModeComparisonItem> items = EmissionsCalculator.compareModes(km);
        LayoutInflater inflater = LayoutInflater.from(requireContext());

        for (ModeComparisonItem item : items) {
            ItemModeComparisonBinding itemBinding = ItemModeComparisonBinding.inflate(
                    inflater, b.comparisonListContainer, false);

            itemBinding.modeName.setText(item.getDisplayName());
            itemBinding.modeEmissions.setText(item.getFormattedCo2e());
            itemBinding.modeComparisonSummary.setText(item.getComparisonSummary());

            if (item.getResult() != null) {
                itemBinding.modeMetadata.setText(item.getResult().getMetadataLabel());
            }

            b.comparisonListContainer.addView(itemBinding.getRoot());
        }
    }

    private static String formatDistance(double km) {
        if (km == Math.floor(km)) {
            return String.format(Locale.ENGLISH, "%.1f", km);
        }
        return String.format(Locale.ENGLISH, "%.2f", km);
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putDouble(ARG_DISTANCE, currentDistance);
    }

    @Override
    public void onDestroyView() {
        b = null;
        super.onDestroyView();
    }
}
