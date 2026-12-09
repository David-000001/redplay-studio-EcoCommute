package com.example.um_ecocommute.journeys;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import com.example.um_ecocommute.EcoCommuteApplication;
import com.example.um_ecocommute.R;
import com.example.um_ecocommute.auth.AuthRepository;
import com.example.um_ecocommute.databinding.FragmentJourneyFormBinding;
import com.google.android.gms.tasks.Task;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.TimeZone;

/** Journey CRUD only (#6/#10); history filters and emissions belong to other workstreams. */
public class JourneyFormFragment extends Fragment {
    private FragmentJourneyFormBinding b;
    private FormState form;
    private AuthRepository accounts;
    private FirebaseAuth.AuthStateListener authListener;
    private CollectionReference trips;
    private final SimpleDateFormat displayDate = new SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH);

    /** Retains the operation and document ID through screen rotation. */
    public static class FormState extends ViewModel {
        public final MutableLiveData<Integer> changed = new MutableLiveData<>(0);
        String uid, id = UUID.randomUUID().toString(), mode = "", distance = "", note = "";
        long date = midnight(System.currentTimeMillis());
        boolean existing, busy, initialized;
        String message = "";
        void notifyChanged() { changed.setValue(changed.getValue() + 1); }
        void reset() {
            id = UUID.randomUUID().toString(); mode = ""; distance = ""; note = "";
            date = midnight(System.currentTimeMillis()); existing = false; message = "";
        }
        void run(Task<Void> task, String success, boolean deleting) {
            busy = true; message = "Waiting for the server. Keep this journey open while saving.";
            notifyChanged();
            String operationOwner = uid;
            task.addOnCompleteListener(result -> {
                if (!java.util.Objects.equals(operationOwner, uid)) return;
                busy = false;
                if (result.isSuccessful()) {
                    if (deleting) reset(); else existing = true;
                    message = success;
                } else {
                    Exception error = result.getException();
                    message = "Operation failed. Your entries and journey ID are kept; you can retry.\n"
                            + (error == null ? "Unknown error" : error.getMessage());
                }
                notifyChanged();
            });
        }
    }

    @Override public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup parent, Bundle state) {
        b = FragmentJourneyFormBinding.inflate(inflater, parent, false);
        form = new ViewModelProvider(this).get(FormState.class);
        accounts = ((EcoCommuteApplication) requireActivity().getApplication()).repository();
        if (!form.initialized) {
            if (state != null) {
                form.uid = state.getString("owner");
                form.id = state.getString("tripId", form.id);
                form.date = state.getLong("date", form.date);
                form.mode = state.getString("mode", "");
                form.distance = state.getString("distance", "");
                form.note = state.getString("note", "");
                form.existing = state.getBoolean("existing");
            }
            form.initialized = true;
        }
        b.dateInput.setOnClickListener(v -> pickDate());
        b.save.setOnClickListener(v -> save());
        b.deleteJourney.setOnClickListener(v -> confirmDelete());
        b.newJourney.setOnClickListener(v -> {
            if (!form.busy) new AlertDialog.Builder(requireContext())
                    .setTitle("Start another journey?")
                    .setMessage("Unsaved entries in this form will be discarded.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("New journey", (dialog, which) -> {
                        form.reset(); render();
                    }).show();
        });
        b.manageJourneys.setOnClickListener(v -> chooseJourney());
        b.back.setOnClickListener(v -> requireActivity().getOnBackPressedDispatcher().onBackPressed());
        return b.getRoot();
    }

    @Override public void onViewCreated(@NonNull View view, Bundle state) {
        super.onViewCreated(view, state);
        form.changed.observe(getViewLifecycleOwner(), revision -> render());
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),
                new OnBackPressedCallback(true) {
                    @Override public void handleOnBackPressed() {
                        if (form.busy) {
                            b.journeyStatus.setText("Please wait for the operation to finish before leaving.");
                            return;
                        }
                        setEnabled(false);
                        requireActivity().getOnBackPressedDispatcher().onBackPressed();
                    }
                });
    }

    @Override public void onStart() {
        super.onStart();
        if (accounts == null) {
            form.message = "Firebase is not configured. Check the selected build variant.";
            render(); return;
        }
        authListener = auth -> {
            String uid = auth.getUid();
            if (!java.util.Objects.equals(uid, form.uid)) {
                form.uid = uid; form.busy = false; form.reset();
            }
            trips = uid == null ? null : FirebaseFirestore.getInstance(auth.getApp())
                    .collection("users").document(uid).collection("trips");
            if (uid == null) form.message = "Sign in through Accounts, then reopen Log a journey.";
            render();
        };
        accounts.auth.addAuthStateListener(authListener);
    }

    private static long midnight(long instant) {
        Calendar c = Calendar.getInstance(); c.setTimeInMillis(instant);
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }
    private static long earliestDate() {
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        c.clear(); c.set(2024, Calendar.JANUARY, 1);
        return c.getTimeInMillis();
    }
    private void pickDate() {
        if (form.busy) return;
        Calendar c = Calendar.getInstance(); c.setTimeInMillis(form.date);
        DatePickerDialog picker = new DatePickerDialog(requireContext(), (view, year, month, day) -> {
            Calendar chosen = Calendar.getInstance(); chosen.clear(); chosen.set(year, month, day);
            form.date = Math.max(chosen.getTimeInMillis(), earliestDate());
            b.dateInput.setText(displayDate.format(new Date(form.date)));
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
        picker.getDatePicker().setMinDate(earliestDate());
        picker.getDatePicker().setMaxDate(System.currentTimeMillis()); picker.show();
    }
    private static String text(EditText input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
    }
    private void capture() {
        if (b == null) return;
        form.distance = text(b.distanceInput); form.note = text(b.noteInput);
        form.mode = modeForId(b.modeGroup.getCheckedChipId());
    }
    private static String modeForId(int id) {
        if (id == R.id.chip_walk) return "walk";
        if (id == R.id.chip_cycle) return "bicycle";
        if (id == R.id.chip_shuttle_bus || id == R.id.chip_public_bus) return "bus";
        if (id == R.id.chip_train) return "train";
        if (id == R.id.chip_carpool) return "rideshare";
        if (id == R.id.chip_car) return "car";
        if (id == R.id.chip_motorcycle) return "motorcycle";
        return "";
    }
    private int idForMode(String mode) {
        switch (mode) {
            case "walk": return R.id.chip_walk;
            case "bicycle": return R.id.chip_cycle;
            case "bus": return R.id.chip_public_bus;
            case "train": return R.id.chip_train;
            case "rideshare": return R.id.chip_carpool;
            case "car": return R.id.chip_car;
            case "motorcycle": return R.id.chip_motorcycle;
            default: return View.NO_ID;
        }
    }
    private boolean ready() {
        return trips != null && accounts != null && form.uid != null
                && form.uid.equals(accounts.auth.getUid()) && !form.busy;
    }
    private void save() {
        if (!ready()) return;
        capture(); boolean valid = true;
        b.dateLayout.setError(null); b.distanceLayout.setError(null); b.noteLayout.setError(null);
        b.modeError.setVisibility(form.mode.isEmpty() ? View.VISIBLE : View.GONE);
        b.modeError.setText("Choose a transport mode.");
        if (form.mode.isEmpty()) valid = false;
        if (form.date < earliestDate() || form.date > System.currentTimeMillis()) {
            b.dateLayout.setError("Choose a date from 01 Jan 2024 through today."); valid = false;
        }
        double km = 0;
        try { km = JourneyValidation.distance(form.distance); }
        catch (IllegalArgumentException e) { b.distanceLayout.setError(e.getMessage()); valid = false; }
        if (form.note.length() > 280) { b.noteLayout.setError("Use 280 characters or fewer."); valid = false; }
        if (!valid) return;
        Map<String, Object> data = new HashMap<>();
        data.put("tripDate", new Timestamp(new Date(form.date)));
        data.put("mode", form.mode); data.put("distanceKm", km); data.put("note", form.note);
        // #12 will supply reviewed factors. An edited journey must not retain an obsolete estimate.
        data.put("factorVersion", "pending"); data.put("estimateStatus", "unavailable");
        data.put("clientRequestId", form.id); data.put("updatedAt", FieldValue.serverTimestamp());
        // Reuse this ID after failure, rotation and repeated taps; never call collection.add().
        com.google.firebase.firestore.DocumentReference document = trips.document(form.id);
        boolean editing = form.existing;
        // Transactions fail when offline, rather than reporting a local queued write as saved.
        Task<Void> operation = document.getFirestore().runTransaction(transaction -> {
            DocumentSnapshot stored = transaction.get(document);
            if (editing && !stored.exists()) throw new IllegalStateException("Journey no longer exists. Reload saved journeys.");
            transaction.set(document, data);
            return null;
        });
        form.run(operation, "Journey saved. You can edit it here or start a new journey.", false);
    }
    private void confirmDelete() {
        if (!ready() || !form.existing) return;
        capture();
        new AlertDialog.Builder(requireContext()).setTitle("Delete this journey?")
                .setMessage("This journey will be permanently removed.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> {
                    if (!ready()) return;
                    com.google.firebase.firestore.DocumentReference document = trips.document(form.id);
                    Task<Void> operation = document.getFirestore().runTransaction(transaction -> {
                        transaction.get(document);
                        transaction.delete(document);
                        return null;
                    });
                    form.run(operation, "Journey deleted.", true);
                }).show();
    }
    private void chooseJourney() {
        if (!ready()) return;
        capture();
        FragmentJourneyFormBinding original = b;
        String owner = form.uid;
        b.manageJourneys.setEnabled(false);
        // A minimal record picker for edit/delete. The separate #11 screen owns filters/history.
        trips.orderBy("tripDate", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .get(Source.SERVER).addOnCompleteListener(result -> {
                    if (b != original || !java.util.Objects.equals(owner, form.uid)) return;
                    b.manageJourneys.setEnabled(ready());
                    if (!result.isSuccessful()) {
                        b.journeyStatus.setText("Could not load journeys. Check your connection and #7 access rules."); return;
                    }
                    List<DocumentSnapshot> rows = result.getResult().getDocuments();
                    if (rows.isEmpty()) { b.journeyStatus.setText("No saved journeys yet."); return; }
                    String[] labels = new String[rows.size()];
                    for (int i = 0; i < rows.size(); i++) {
                        DocumentSnapshot row = rows.get(i);
                        Date date = row.getDate("tripDate");
                        labels[i] = (date == null ? "Unknown date" : displayDate.format(date))
                                + " · " + row.getString("mode") + " · " + row.getDouble("distanceKm") + " km";
                    }
                    new AlertDialog.Builder(requireContext()).setTitle("Choose a journey to edit or delete")
                            .setItems(labels, (dialog, index) -> {
                                if (!ready() || b != original) return;
                                new AlertDialog.Builder(requireContext()).setTitle("Open saved journey?")
                                        .setMessage("Unsaved entries in this form will be discarded.")
                                        .setNegativeButton("Cancel", null)
                                        .setPositiveButton("Open", (confirmation, which) -> {
                                            if (!ready() || b != original) return;
                                            DocumentSnapshot row = rows.get(index);
                                            Date date = row.getDate("tripDate");
                                            form.id = row.getId(); form.existing = true;
                                            form.date = date == null ? midnight(System.currentTimeMillis()) : date.getTime();
                                            form.mode = row.getString("mode") == null ? "" : row.getString("mode");
                                            Double distance = row.getDouble("distanceKm");
                                            form.distance = distance == null ? "" : distance.toString();
                                            form.note = row.getString("note") == null ? "" : row.getString("note");
                                            form.message = "Editing a saved journey. Save to apply changes."; render();
                                        }).show();
                            }).setNegativeButton("Cancel", null).show();
                });
    }
    private void render() {
        if (b == null) return;
        b.dateLayout.setError(null); b.distanceLayout.setError(null);
        b.noteLayout.setError(null); b.modeError.setVisibility(View.GONE);
        b.title.setText(form.existing ? "Edit journey" : "New journey");
        b.dateInput.setText(displayDate.format(new Date(form.date)));
        b.distanceInput.setText(form.distance); b.noteInput.setText(form.note);
        int id = idForMode(form.mode);
        if (id == View.NO_ID) b.modeGroup.clearCheck(); else b.modeGroup.check(id);
        boolean enabled = ready();
        b.save.setEnabled(enabled); b.newJourney.setEnabled(enabled);
        b.manageJourneys.setEnabled(enabled); b.deleteJourney.setEnabled(enabled && form.existing);
        b.dateInput.setEnabled(enabled); b.distanceInput.setEnabled(enabled); b.noteInput.setEnabled(enabled);
        for (int i = 0; i < b.modeGroup.getChildCount(); i++) b.modeGroup.getChildAt(i).setEnabled(enabled);
        b.back.setEnabled(!form.busy);
        b.journeyStatus.setText(form.message);
    }
    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        capture(); out.putString("owner", form.uid); out.putString("tripId", form.id);
        out.putLong("date", form.date); out.putString("mode", form.mode);
        out.putString("distance", form.distance); out.putString("note", form.note);
        out.putBoolean("existing", form.existing); super.onSaveInstanceState(out);
    }
    @Override public void onStop() {
        capture();
        if (accounts != null && authListener != null) accounts.auth.removeAuthStateListener(authListener);
        super.onStop();
    }
    @Override public void onDestroyView() { b = null; super.onDestroyView(); }
}
