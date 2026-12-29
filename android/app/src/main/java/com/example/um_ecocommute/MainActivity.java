package com.example.um_ecocommute;

import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;

import com.example.um_ecocommute.auth.AuthFragment;
import com.example.um_ecocommute.databinding.ActivityMainBinding;
import com.example.um_ecocommute.emissions.EmissionsComparisonFragment;
import com.example.um_ecocommute.history.HistoryFragment;
import com.example.um_ecocommute.home.HomeFragment;
import com.example.um_ecocommute.journeys.JourneyFormFragment;
import com.example.um_ecocommute.modules.ModuleFragment;

public class MainActivity extends AppCompatActivity {

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);

        ActivityMainBinding binding =
                ActivityMainBinding.inflate(getLayoutInflater());

        setContentView(binding.getRoot());

        if (BuildConfig.USE_EMULATORS
                && android.os.Build.VERSION.SDK_INT >= 37
                && checkSelfPermission(
                "android.permission.ACCESS_LOCAL_NETWORK")
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {

            requestPermissions(
                    new String[]{
                            "android.permission.ACCESS_LOCAL_NETWORK"
                    },
                    1001
            );
        }

        ViewCompat.setOnApplyWindowInsetsListener(
                binding.getRoot(),
                (view, insets) -> {

                    Insets bars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                                    | WindowInsetsCompat.Type.ime()
                    );

                    view.setPadding(
                            bars.left, bars.top,
                            bars.right, bars.bottom
                    );

                    return insets;
                }
        );

        if (state == null) {
            getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.screen_container, new HomeFragment())
                    .commit();
        }
    }

    public void navigate(String route) {

        Toast.makeText(
                this,
                "route=" + route,
                Toast.LENGTH_LONG
        ).show();

        Fragment screen;

        if ("/auth".equals(route)) {
            screen = new AuthFragment();
        } else if ("/journeys".equals(route)) {
            screen = new JourneyFormFragment();
        } else if ("/history".equals(route)) {
            screen = new HistoryFragment();
        } else if ("/emissions-comparison".equals(route)) {
            screen = EmissionsComparisonFragment.newInstance(5.0);
        } else if ("/trends".equals(route)) {
            screen = new com.example.um_ecocommute.trends.TrendsFragment();
        } else if ("/climate".equals(route)) {
            screen = new com.example.um_ecocommute.modules.ClimateFragment();
        } else if ("/reports".equals(route)) {
            screen = new com.example.um_ecocommute.reporting.AdminReportsFragment();
        } else {
            screen = ModuleFragment.forRoute(route);
        }

        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.screen_container, screen)
                .addToBackStack(route)
                .commit();
    }

    public void openJourneyForEdit(String tripId) {

        if (tripId == null || tripId.trim().isEmpty()) {
            Toast.makeText(
                    this,
                    "Invalid journey ID",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        JourneyFormFragment fragment = JourneyFormFragment.newInstance(tripId);

        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.screen_container, fragment)
                .addToBackStack("journey_edit")
                .commit();
    }
}
