package com.example.um_ecocommute;

import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.espresso.NoMatchingViewException;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.example.um_ecocommute.auth.AuthRepository;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.FirebaseApp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.concurrent.TimeUnit;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.assertion.ViewAssertions.*;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class Nfr02JourneyTest {
  private AuthRepository repository() {
    assertTrue("Tests must use localDebug", BuildConfig.USE_EMULATORS);
    return ((EcoCommuteApplication) ApplicationProvider.getApplicationContext()).repository();
  }

  private void waitText(int id, String text) throws Exception {
    long deadline = System.currentTimeMillis() + 20000;
    while (true) {
      try {
        onView(withId(id)).check(matches(withText(text)));
        return;
      } catch (AssertionError | NoMatchingViewException e) {
        if (System.currentTimeMillis() > deadline) throw e;
        Thread.sleep(200);
      }
    }
  }

  private void clearTrips(FirebaseFirestore db, String uid) throws Exception {
    QuerySnapshot trips = Tasks.await(
        db.collection("users").document(uid).collection("trips").get(),
        20, TimeUnit.SECONDS);
    for (DocumentSnapshot trip : trips.getDocuments()) {
      Tasks.await(trip.getReference().delete(), 20, TimeUnit.SECONDS);
    }
  }

  @Test
  public void savedJourneyReopensWithFieldsAndRetryKeepsOneDocument() throws Exception {
    AuthRepository repo = repository();
    FirebaseFirestore db = FirebaseFirestore.getInstance(
        FirebaseApp.getInstance("ecocommute-local"));
    repo.signOut();
    EmulatorTestSupport.signInWithRetry(
        repo, "student2@ecocommute.test", "EcoCommute-local-2026!");
    String uid = repo.auth.getCurrentUser().getUid();
    clearTrips(db, uid);
    repo.signOut();

    try (ActivityScenario<MainActivity> activity =
             ActivityScenario.launch(MainActivity.class)) {
      EmulatorTestSupport.waitForWindowFocus(activity);
      onView(withId(R.id.accounts)).perform(scrollTo(), click());
      onView(withId(R.id.email)).perform(scrollTo(),
          replaceText("student2@ecocommute.test"));
      onView(withId(R.id.password)).perform(scrollTo(),
          replaceText("EcoCommute-local-2026!"), closeSoftKeyboard());
      onView(withId(R.id.sign_in)).perform(scrollTo(), click());
      waitText(R.id.profile_summary, "Local student2\nRole: student");
      onView(withId(R.id.back)).perform(scrollTo(), click());

      onView(withId(R.id.journeys)).perform(scrollTo(), click());
      onView(withId(R.id.chip_public_bus)).perform(scrollTo(), click());
      onView(withId(R.id.distance_input)).perform(scrollTo(),
          replaceText("7.5"), closeSoftKeyboard());
      onView(withId(R.id.note_input)).perform(scrollTo(),
          replaceText("Private retry trip"), closeSoftKeyboard());
      onView(withId(R.id.save)).perform(scrollTo(), click());
      waitText(R.id.journey_status,
          "Journey saved. You can edit it here or start a new journey.");

      QuerySnapshot before = Tasks.await(
          db.collection("users").document(uid).collection("trips").get(),
          20, TimeUnit.SECONDS);
      assertEquals(1, before.size());
      String tripId = before.getDocuments().get(0).getId();

      onView(withId(R.id.back)).perform(scrollTo(), click());
      onView(withId(R.id.history)).perform(scrollTo(), click());
      waitText(R.id.statusText, "1 journey(s) found.");
      onView(withId(R.id.journey_item)).perform(click());
      waitText(R.id.journey_status,
          "Editing a saved journey. Save to apply changes.");
      onView(withId(R.id.chip_public_bus)).check(matches(isChecked()));
      onView(withId(R.id.note_input)).check(matches(withText("Private retry trip")));

      onView(withId(R.id.save)).perform(scrollTo(), click());
      waitText(R.id.journey_status,
          "Journey saved. You can edit it here or start a new journey.");
      QuerySnapshot after = Tasks.await(
          db.collection("users").document(uid).collection("trips").get(),
          20, TimeUnit.SECONDS);
      assertEquals(1, after.size());
      assertEquals(tripId, after.getDocuments().get(0).getId());
    } finally {
      EmulatorTestSupport.signInWithRetry(
          repo, "student2@ecocommute.test", "EcoCommute-local-2026!");
      clearTrips(db, repo.auth.getCurrentUser().getUid());
      repo.signOut();
    }
  }
}
