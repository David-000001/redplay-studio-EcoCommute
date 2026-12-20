git log --oneline --decorate -5git log --oneline --decorate -5package com.example.um_ecocommute.history;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.um_ecocommute.databinding.ItemJourneyHistoryBinding;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.JourneyViewHolder> {

    private final List<JourneyRow> rows = new ArrayList<>();

    private final SimpleDateFormat dateFormat =
            new SimpleDateFormat(
                    "EEE, dd MMM yyyy",
                    Locale.getDefault()
            );

    // Journey data model
    public static class JourneyRow {

        public final Date tripDate;
        public final String mode;
        public final double distanceKm;
        public final String estimateStatus;
        public final Double co2eKg;
        public final String note;

        public JourneyRow(
                Date tripDate,
                String mode,
                double distanceKm,
                String estimateStatus,
                Double co2eKg,
                String note) {

            this.tripDate = tripDate;
            this.mode = mode;
            this.distanceKm = distanceKm;
            this.estimateStatus = estimateStatus;
            this.co2eKg = co2eKg;
            this.note = note;
        }
    }

    // Update journey list
    public void submitRows(List<JourneyRow> newRows) {

        rows.clear();
        rows.addAll(newRows);

        notifyDataSetChanged();
    }

    // Create each journey card
    @NonNull
    @Override
    public JourneyViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType) {

        ItemJourneyHistoryBinding binding =
                ItemJourneyHistoryBinding.inflate(
                        LayoutInflater.from(parent.getContext()),
                        parent,
                        false
                );

        return new JourneyViewHolder(binding);
    }

    // Display journey information
    @Override
    public void onBindViewHolder(
            @NonNull JourneyViewHolder holder,
            int position) {

        JourneyRow row = rows.get(position);

        holder.b.tripDateText.setText(
                dateFormat.format(row.tripDate)
        );

        holder.b.tripModeText.setText(
                displayMode(row.mode)
        );

        holder.b.tripDistanceText.setText(
                String.format(
                        Locale.getDefault(),
                        "%.2f km",
                        row.distanceKm
                )
        );

        // Display CO2 only when an estimate is available
        if ("estimated".equals(row.estimateStatus)
                && row.co2eKg != null) {

            holder.b.tripCo2Text.setText(
                    String.format(
                            Locale.getDefault(),
                            "Estimated emissions: %.3f kg CO₂e",
                            row.co2eKg
                    )
            );

        } else {

            holder.b.tripCo2Text.setText(
                    "CO₂ estimate unavailable"
            );
        }

        // Display journey note
        if (row.note == null ||
                row.note.trim().isEmpty()) {

            holder.b.tripNoteText.setText("No note");

        } else {

            holder.b.tripNoteText.setText(row.note);
        }
    }

    // Convert database mode into readable text
    private String displayMode(String mode) {

        switch (mode) {

            case "walk":
                return "Walking";

            case "bicycle":
                return "Bicycle";

            case "bus":
                return "Bus";

            case "train":
                return "Train";

            case "car":
                return "Car";

            case "motorcycle":
                return "Motorcycle";

            case "rideshare":
                return "Carpool";

            default:
                return "Other";
        }
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }

    // ViewHolder
    static class JourneyViewHolder
            extends RecyclerView.ViewHolder {

        final ItemJourneyHistoryBinding b;

        JourneyViewHolder(
                ItemJourneyHistoryBinding binding) {

            super(binding.getRoot());

            b = binding;
        }
    }
}
