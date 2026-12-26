package com.example.um_ecocommute.reporting;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;

import com.example.um_ecocommute.EcoCommuteApplication;
import com.example.um_ecocommute.auth.AuthRepository;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.MetadataChanges;

/** UI access gate for #16. Firestore rules remain the authority for summary access. */
public class AdminReportsFragment extends Fragment {
    private AuthRepository accounts;
    private FirebaseAuth.AuthStateListener authListener;
    private ListenerRegistration roleListener;
    private TextView status;
    private LinearLayout adminPanel;
    private int generation;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             ViewGroup parent, Bundle state) {
        LinearLayout root = new LinearLayout(requireContext());
        root.setOrientation(LinearLayout.VERTICAL);
        int padding = Math.round(24 * getResources().getDisplayMetrics().density);
        root.setPadding(padding, padding, padding, padding);
        root.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        TextView title = new TextView(requireContext());
        title.setText("Admin reporting");
        title.setTextSize(24);
        root.addView(title);

        status = new TextView(requireContext());
        status.setPadding(0, padding, 0, padding);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        root.addView(status);

        adminPanel = new LinearLayout(requireContext());
        adminPanel.setOrientation(LinearLayout.VERTICAL);
        adminPanel.setVisibility(View.GONE);
        root.addView(adminPanel);

        MaterialButton retry = new MaterialButton(requireContext());
        retry.setText("Check access again");
        retry.setOnClickListener(v -> checkAccess());
        root.addView(retry);

        MaterialButton back = new MaterialButton(requireContext());
        back.setText("Back");
        back.setOnClickListener(v -> requireActivity()
                .getOnBackPressedDispatcher().onBackPressed());
        root.addView(back);

        accounts = ((EcoCommuteApplication) requireActivity()
                .getApplication()).repository();
        deny("Checking access...");
        return root;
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
        if (status == null) return;
        deny("Checking administrator role with the server...");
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
        // Reuse the app's repository, including its named local Firebase instance.
        roleListener = accounts.profile(uid)
                .addSnapshotListener(MetadataChanges.INCLUDE, (snapshot, error) -> {
                    if (request != generation || status == null
                            || !uid.equals(accounts.auth.getUid())) return;

                    if (error != null) {
                        deny("Could not verify access. Check the Firebase emulator and try again.");
                        return;
                    }
                    // Cached or locally pending changes never grant administrator access.
                    if (snapshot == null || snapshot.getMetadata().isFromCache()
                            || snapshot.getMetadata().hasPendingWrites()) {
                        deny("Waiting for server verification. Keep the Firebase emulator running.");
                        return;
                    }
                    if (!snapshot.exists()
                            || !"admin".equals(snapshot.getString("role"))) {
                        deny("Access denied. This page is for administrators only.");
                        return;
                    }

                    status.setText("Administrator access verified.");
                    adminPanel.removeAllViews();
                    TextView placeholder = new TextView(requireContext());
                    placeholder.setText("The reporting screen will be added here next.");
                    adminPanel.addView(placeholder);
                    adminPanel.setVisibility(View.VISIBLE);
                });
    }

    private void deny(String message) {
        if (adminPanel != null) {
            adminPanel.removeAllViews();
            adminPanel.setVisibility(View.GONE);
        }
        if (status != null) status.setText(message);
    }

    private void stopRoleListener() {
        generation++;
        if (roleListener != null) {
            roleListener.remove();
            roleListener = null;
        }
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
        status = null;
        adminPanel = null;
        super.onDestroyView();
    }
}
