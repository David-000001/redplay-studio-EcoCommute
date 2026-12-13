package com.example.um_ecocommute.modules;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import com.example.um_ecocommute.R;
import com.example.um_ecocommute.databinding.FragmentClimateBinding;

/** Climate lesson, quiz and challenges (issue #14). */
public class ClimateFragment extends Fragment {
    @Override public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup parent, Bundle state) {
        FragmentClimateBinding b = FragmentClimateBinding.inflate(inflater, parent, false);
        b.title.setText(R.string.climate_lesson_title);
        b.description.setText(R.string.climate_lesson_placeholder);
        b.back.setOnClickListener(v -> requireActivity().getOnBackPressedDispatcher().onBackPressed());
        return b.getRoot();
    }
}