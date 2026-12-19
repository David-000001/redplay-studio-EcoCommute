package com.example.um_ecocommute.modules;

/** Quiz content for lesson commuting-basics-v1 (issue #14). */
public final class ClimateQuiz {
    public static final String LESSON_ID = "commuting-basics-v1";

    public static final class Question {
        public final String text;
        public final String[] options;
        public final int correct;
        public final String explanation;

        Question(String text, String[] options, int correct, String explanation) {
            this.text = text; this.options = options; this.correct = correct; this.explanation = explanation;
        }
    }

    public static final Question[] QUESTIONS = {
            new Question(
                    "According to the IPCC, approximately what percentage of global energy-related CO\u2082 emissions came from the transport sector in 2019?",
                    new String[]{"23%", "12%", "35%", "50%"}, 0,
                    "According to the IPCC, the transport sector accounted for 23% of global energy-related CO\u2082 emissions in 2019. This is a global sector figure, and it highlights why sustainable transport matters for climate action."),
            new Question(
                    "What is the main objective of SDG Target 13.3?",
                    new String[]{"To increase the number of vehicles on the road", "To promote international tourism",
                            "To improve climate change education and awareness", "To encourage the use of fossil fuels"}, 2,
                    "SDG Target 13.3 aims to improve education, awareness, and capacity related to climate change. It encourages people to understand environmental challenges and take informed action."),
            new Question(
                    "Which of the following transportation methods produces no direct vehicle exhaust emissions?",
                    new String[]{"Driving a petrol-powered car", "Riding a motorcycle", "Taking a fuel-powered shuttle bus", "Walking"}, 3,
                    "Walking does not use motor fuel and produces no direct vehicle exhaust emissions (cycling has none either). It is a practical option for students who live close to campus."),
            new Question(
                    "How does carpooling contribute to sustainable campus transportation?",
                    new String[]{"By increasing the number of vehicles on the road", "By allowing multiple students to share one vehicle",
                            "By encouraging students to drive separately", "By increasing fuel consumption through unnecessary trips"}, 1,
                    "Carpooling lets several students travel together in one vehicle instead of driving separately. The vehicle's emissions are shared among passengers, which can reduce emissions per person compared with separate car journeys."),
            new Question(
                    "Which gas is a main product of burning petrol or diesel that contributes to global warming?",
                    new String[]{"Oxygen", "Argon", "Carbon dioxide", "Nitrogen"}, 2,
                    "Burning fossil fuels releases carbon dioxide (CO\u2082), a greenhouse gas that contributes to global warming. Choosing lower-emission ways to travel can help reduce CO\u2082 emissions.")
    };

    /** Counts correct answers. chosen[i] is the selected option index, or -1 if unanswered. */
    public static int score(int[] chosen) {
        int score = 0;
        for (int i = 0; i < QUESTIONS.length && i < chosen.length; i++) {
            if (chosen[i] == QUESTIONS[i].correct) score++;
        }
        return score;
    }

    private ClimateQuiz() {}
}