package com.example.um_ecocommute.modules;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.RadioButton;
import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import com.example.um_ecocommute.EcoCommuteApplication;
import com.example.um_ecocommute.auth.AuthRepository;
import com.example.um_ecocommute.databinding.FragmentClimateBinding;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Climate lesson, quiz, score and saved attempts (issue #14). */
public class ClimateFragment extends Fragment {
    private static final String LESSON_TITLE = "Your campus commute and SDG 13.3";
    private static final String LESSON_TEXT =
            "Every day, students travel to campus by car, motorcycle, bus, train, or on foot. These choices affect our environment because petrol and diesel vehicles release carbon dioxide (CO\u2082) when fuel is burned.\n\n"
                    + "According to the IPCC, in 2019 the transport sector accounted for 23% of global energy-related CO\u2082 emissions [2]. This is a global sector figure, not an estimate of emissions from an individual student's journey.\n\n"
                    + "SDG Target 13.3 aims to improve education, awareness, and capacity to respond to climate change [1]. Learning about commuting helps students connect climate action with everyday decisions.\n\n"
                    + "For shorter, safe journeys, walking or cycling can avoid direct vehicle exhaust emissions. Public transport offers an alternative to travelling alone by car. Students who need a car can consider carpooling, where several people share one vehicle instead of taking separate cars [3]. In a shared ride, the vehicle's emissions can be allocated across its passengers, although actual emissions depend on the journey and vehicle.\n\n"
                    + "When comparing transport modes, use the same travel distance and treat the results as illustrative estimates rather than measured emissions savings.\n\n"
                    + "A sustainable commute starts with awareness: consider the options available, choose a practical lower-emission journey when possible, and encourage classmates to do the same.\n\n"
                    + "Sources: [1] UN, Goal 13: Climate Action. [2] IPCC AR6 WGIII, Chapter 10: Transport. [3] US EPA, What You Can Do About Climate Change: Transportation.";

    private static final String[] LETTERS = {"A", "B", "C", "D"};

    private FragmentClimateBinding b;
    private AuthRepository accounts;
    private RadioButton[] radios;
    private String attemptId;
    private int lastScore;
    private boolean saving, saved;
    private int index = -1;
    private final int[] chosen = new int[ClimateQuiz.QUESTIONS.length];

    @Override public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup parent, Bundle state) {
        b = FragmentClimateBinding.inflate(inflater, parent, false);
        radios = new RadioButton[]{b.optionA, b.optionB, b.optionC, b.optionD};
        accounts = ((EcoCommuteApplication) requireActivity().getApplication()).repository();
        b.saveRetry.setOnClickListener(v -> saveAttempt());
        b.back.setOnClickListener(v -> requireActivity().getOnBackPressedDispatcher().onBackPressed());
        showLesson();
        return b.getRoot();
    }

    private void showLesson() {
        b.saveRetry.setVisibility(View.GONE);
        b.title.setText(LESSON_TITLE);
        b.description.setText(LESSON_TEXT);
        b.options.setVisibility(View.GONE);
        b.feedback.setVisibility(View.GONE);
        b.primary.setText("Start quiz");
        b.primary.setOnClickListener(v -> startQuiz());
    }

    private void startQuiz() {
        Arrays.fill(chosen, -1);
        index = 0;
        showQuestion();
    }

    private void showQuestion() {
        b.saveRetry.setVisibility(View.GONE);
        ClimateQuiz.Question q = ClimateQuiz.QUESTIONS[index];
        b.title.setText("Question " + (index + 1) + " of " + ClimateQuiz.QUESTIONS.length);
        b.description.setText(q.text);
        b.options.clearCheck();
        for (int i = 0; i < radios.length; i++) {
            radios[i].setText(LETTERS[i] + ". " + q.options[i]);
            radios[i].setEnabled(true);
        }
        b.options.setVisibility(View.VISIBLE);
        b.feedback.setVisibility(View.GONE);
        b.primary.setText("Check answer");
        b.primary.setOnClickListener(v -> checkAnswer());
    }

    private void checkAnswer() {
        int checkedId = b.options.getCheckedRadioButtonId();
        if (checkedId == -1) {
            b.feedback.setText("Choose an answer first.");
            b.feedback.setVisibility(View.VISIBLE);
            return;
        }
        ClimateQuiz.Question q = ClimateQuiz.QUESTIONS[index];
        int picked = b.options.indexOfChild(b.options.findViewById(checkedId));
        chosen[index] = picked;
        for (RadioButton r : radios) r.setEnabled(false);
        String verdict = picked == q.correct ? "Correct. " : "Not quite. ";
        b.feedback.setText(verdict + "The correct answer is "
                + LETTERS[q.correct] + ". " + q.options[q.correct] + ".\n\n" + q.explanation);
        b.feedback.setVisibility(View.VISIBLE);
        boolean last = index == ClimateQuiz.QUESTIONS.length - 1;
        b.primary.setText(last ? "See score" : "Next question");
        b.primary.setOnClickListener(v -> {
            if (last) showResult(); else { index++; showQuestion(); }
        });
    }

    private void showResult() {
        lastScore = ClimateQuiz.score(chosen);
        attemptId = UUID.randomUUID().toString(); // one ID per attempt, reused on retry
        saved = false;
        b.title.setText("Your score");
        b.description.setText("You scored " + lastScore + " out of " + ClimateQuiz.QUESTIONS.length + ".");
        b.options.setVisibility(View.GONE);
        b.primary.setText("Try again");
        b.primary.setOnClickListener(v -> { if (!saving) startQuiz(); });
        b.saveRetry.setVisibility(View.GONE);
        saveAttempt();
    }

    private void showSaveStatus(String message, boolean canRetry) {
        if (b == null) return;
        b.feedback.setText(message);
        b.feedback.setVisibility(View.VISIBLE);
        b.saveRetry.setVisibility(canRetry ? View.VISIBLE : View.GONE);
    }

    /** Appends one document to users/{uid}/quizAttempts (rules: create only, never update). */
    private void saveAttempt() {
        if (saving || saved) return;
        if (accounts == null || accounts.auth.getUid() == null) {
            showSaveStatus("Your score was not saved. Sign in through Accounts and take the quiz again to record it.", false);
            return;
        }
        FirebaseFirestore db = FirebaseFirestore.getInstance(accounts.auth.getApp());
        DocumentReference doc = db.collection("users").document(accounts.auth.getUid())
                .collection("quizAttempts").document(attemptId);
        List<Integer> answers = new ArrayList<>();
        for (int c : chosen) answers.add(c);
        Map<String, Object> data = new HashMap<>();
        data.put("lessonId", ClimateQuiz.LESSON_ID);
        data.put("score", lastScore);
        data.put("totalQuestions", ClimateQuiz.QUESTIONS.length);
        data.put("answers", answers);
        data.put("attemptedAt", FieldValue.serverTimestamp());
        data.put("createdAt", FieldValue.serverTimestamp());
        saving = true;
        showSaveStatus("Saving your score...", false);
        FragmentClimateBinding original = b;
        // A transaction fails when offline instead of reporting a queued local write as saved.
        db.runTransaction(tx -> {
            if (!tx.get(doc).exists()) tx.set(doc, data);
            return null;
        }).addOnCompleteListener(task -> {
            saving = false;
            if (b == null || b != original) return;
            if (task.isSuccessful()) {
                saved = true;
                showSaveStatus("Score saved to your account.", false);
            } else {
                showSaveStatus("Could not save your score. Check your connection, then try again.", true);
            }
        });
    }

    @Override public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}