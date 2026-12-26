package com.example.um_ecocommute;

import androidx.test.core.app.ActivityScenario;
import com.example.um_ecocommute.auth.AuthRepository;
import com.google.android.gms.tasks.Tasks;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** Helpers for the shared CI emulator, where cold starts and network calls can be slow. */
final class EmulatorTestSupport {
  private EmulatorTestSupport() {}

  /** Espresso only waits 10 seconds for the activity window to take focus. */
  static void waitForWindowFocus(ActivityScenario<MainActivity> scenario) throws Exception {
    long deadline = System.currentTimeMillis() + 45_000;
    while (System.currentTimeMillis() < deadline) {
      final boolean[] focused = {false};
      scenario.onActivity(activity ->
          focused[0] = activity.getWindow().getDecorView().hasWindowFocus());
      if (focused[0]) return;
      Thread.sleep(250);
    }
    throw new AssertionError("MainActivity window did not gain focus within 45 seconds");
  }

  /** Retries Auth-emulator sign-in to absorb transient transport failures. */
  static void signInWithRetry(AuthRepository repo, String email, String password) throws Exception {
    for (int attempt = 1; attempt <= 4; attempt++) {
      try {
        Tasks.await(repo.signIn(email, password), 30, TimeUnit.SECONDS);
        return;
      } catch (ExecutionException | TimeoutException e) {
        if (attempt == 4) throw e;
        Thread.sleep(2000L * attempt);
      }
    }
  }
}
