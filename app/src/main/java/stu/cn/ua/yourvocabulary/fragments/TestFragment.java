package stu.cn.ua.yourvocabulary.fragments;

import android.content.Context;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.RelativeLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import stu.cn.ua.yourvocabulary.R;
import stu.cn.ua.yourvocabulary.Word;
import stu.cn.ua.yourvocabulary.service.DictionaryLoader;

public class TestFragment extends Fragment implements DictionaryLoader.LoadCallback {

    private static final String TAG = "TestFragment";

    public static final String MODE_CHOICE = "mode_choice";
    public static final String MODE_INPUT = "mode_input";

    private static final String ARG_MODE = "arg_mode";
    private static final String ARG_LANGUAGE = "arg_language";
    private static final String ARG_QUESTION_COUNT = "arg_question_count";
    private static final String ARG_TIMER_SECONDS = "arg_timer_seconds";

    private NavigationRouter router;
    private String mode;
    private String language;
    private int totalQuestions;
    private int timerSecondsSetting;

    private List<Word> allLoadedWords = new ArrayList<>();
    private List<Word> wordList = new ArrayList<>();
    private final List<WordResultRecord> sessionRecords = new ArrayList<>();

    private int currentIndex = 0;
    private int correctCount = 0;
    private int wrongCount = 0;
    private boolean isFromCloud = true;

    private CountDownTimer timer;
    private long timeRemainingMillis;
    private boolean isAnswered = false;
    private boolean isTestFinished = false;

    private ProgressBar progressBar;
    private MaterialCardView cardOfflineWarning;
    private ScrollView scrollContent, layoutResultContainer;
    private TextView tvTimer, tvQuestionCounter, tvOriginalWord, tvCorrectAnswer, tvUserAnswer;
    private TextView tvResultPercent, tvResultCorrectCount, tvResultWrongCount, tvResultTotalCount, tvSyncStatus;
    private RelativeLayout layoutChoice, layoutInput;
    private final Button[] optionButtons = new Button[4];
    private TextInputLayout tilAnswer;
    private TextInputEditText etAnswer;
    private Button btnCheckInput, btnContinue, btnFinishEarly, btnReturnToSettingsFromResult;

    private static class WordResultRecord {
        final Word word;
        final boolean isCorrect;

        WordResultRecord(Word word, boolean isCorrect) {
            this.word = word;
            this.isCorrect = isCorrect;
        }
    }

    public static TestFragment newInstance(String mode, String language,
                                           int questionCount, int timerSeconds) {
        Bundle args = new Bundle();
        args.putString(ARG_MODE, mode);
        args.putString(ARG_LANGUAGE, language);
        args.putInt(ARG_QUESTION_COUNT, questionCount);
        args.putInt(ARG_TIMER_SECONDS, timerSeconds);
        TestFragment fragment = new TestFragment();
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        router = (NavigationRouter) context;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_test, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        readArgs();
        initViews(view);
        setupModeUI();

        if (savedInstanceState != null) {
            restoreState(savedInstanceState);
        } else {
            DictionaryLoader.getInstance().loadWords(requireContext(), language, this);
        }
    }

    private void readArgs() {
        if (getArguments() != null) {
            mode = getArguments().getString(ARG_MODE, MODE_CHOICE);
            language = getArguments().getString(ARG_LANGUAGE, "EN");
            totalQuestions = getArguments().getInt(ARG_QUESTION_COUNT, 5);
            timerSecondsSetting = getArguments().getInt(ARG_TIMER_SECONDS, 20);
        }
    }

    private void initViews(View view) {
        progressBar = view.findViewById(R.id.progressBar);
        cardOfflineWarning = view.findViewById(R.id.cardOfflineWarning);
        scrollContent = view.findViewById(R.id.scrollContent);
        layoutResultContainer = view.findViewById(R.id.layoutResultContainer);

        tvTimer = view.findViewById(R.id.tvTimer);
        tvQuestionCounter = view.findViewById(R.id.tvQuestionCounter);
        tvOriginalWord = view.findViewById(R.id.tvOriginalWord);
        tvCorrectAnswer = view.findViewById(R.id.tvCorrectAnswer);
        tvUserAnswer = view.findViewById(R.id.tvUserAnswer);

        tvResultPercent = view.findViewById(R.id.tvResultPercent);
        tvResultCorrectCount = view.findViewById(R.id.tvResultCorrectCount);
        tvResultWrongCount = view.findViewById(R.id.tvResultWrongCount);
        tvResultTotalCount = view.findViewById(R.id.tvResultTotalCount);
        tvSyncStatus = view.findViewById(R.id.tvSyncStatus);

        layoutChoice = view.findViewById(R.id.layoutChoiceContainer);
        layoutInput = view.findViewById(R.id.layoutInputContainer);

        optionButtons[0] = view.findViewById(R.id.btnOption1);
        optionButtons[1] = view.findViewById(R.id.btnOption2);
        optionButtons[2] = view.findViewById(R.id.btnOption3);
        optionButtons[3] = view.findViewById(R.id.btnOption4);

        tilAnswer = view.findViewById(R.id.tilAnswer);
        etAnswer = view.findViewById(R.id.etAnswer);
        btnCheckInput = view.findViewById(R.id.btnCheckInput);
        btnContinue = view.findViewById(R.id.btnContinue);
        btnFinishEarly = view.findViewById(R.id.btnFinishEarly);
        btnReturnToSettingsFromResult = view.findViewById(R.id.btnReturnToSettingsFromResult);

        btnFinishEarly.setOnClickListener(v -> finishTestNow());
        btnReturnToSettingsFromResult.setOnClickListener(v -> router.returnToSettings());
        btnContinue.setOnClickListener(v -> goToNextQuestion());
        btnCheckInput.setOnClickListener(v -> checkInputAnswer());
    }

    private void setupModeUI() {
        if (MODE_INPUT.equals(mode)) {
            layoutChoice.setVisibility(View.GONE);
            layoutInput.setVisibility(View.VISIBLE);
        } else {
            layoutChoice.setVisibility(View.VISIBLE);
            layoutInput.setVisibility(View.GONE);
        }
        tvCorrectAnswer.setVisibility(View.GONE);
        tvUserAnswer.setVisibility(View.GONE);
    }

    // --- Реалізація DictionaryLoader.LoadCallback ---

    @Override
    public void onLoadingStarted() {
        if (!isAdded()) return;
        progressBar.setVisibility(View.VISIBLE);
        scrollContent.setVisibility(View.GONE);
        layoutResultContainer.setVisibility(View.GONE);
    }

    @Override
    public void onWordsLoaded(List<Word> words, boolean isFromCloud) {
        if (!isAdded()) return;
        this.isFromCloud = isFromCloud;
        progressBar.setVisibility(View.GONE);
        scrollContent.setVisibility(View.VISIBLE);

        cardOfflineWarning.setVisibility(isFromCloud ? View.GONE : View.VISIBLE);

        if (!wordList.isEmpty()) {
            return;
        }

        allLoadedWords = new ArrayList<>(words);
        int limit = Math.min(totalQuestions, allLoadedWords.size());
        wordList = new ArrayList<>(allLoadedWords.subList(0, limit));
        timeRemainingMillis = timerSecondsSetting * 1000L;
        loadQuestion();
    }

    @Override
    public void onLoadingError(String message) {
        if (!isAdded()) return;
        progressBar.setVisibility(View.GONE);
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
        router.navigateBack();
    }

    // --- Логіка тестування ---

    private void loadQuestion() {
        if (wordList == null || wordList.isEmpty()) return;
        if (currentIndex >= wordList.size()) {
            finishTestNow();
            return;
        }

        isAnswered = false;
        setButtonState(false, R.color.btn_disabled_bg, R.color.btn_disabled_text);
        tvCorrectAnswer.setVisibility(View.GONE);
        tvUserAnswer.setVisibility(View.GONE);

        Word currentWord = wordList.get(currentIndex);
        tvOriginalWord.setText(currentWord.getOriginal());
        tvQuestionCounter.setText(getString(R.string.question_counter,
                currentIndex + 1, wordList.size()));

        if (currentIndex == wordList.size() - 1) {
            btnContinue.setText(R.string.btn_finish_test);
        } else {
            btnContinue.setText(R.string.btn_continue);
        }

        if (MODE_CHOICE.equals(mode)) {
            layoutChoice.setVisibility(View.VISIBLE);
            setupChoiceOptions(currentWord);
        } else {
            layoutInput.setVisibility(View.VISIBLE);
            etAnswer.setText("");
            etAnswer.setEnabled(true);
            btnCheckInput.setEnabled(true);
            tilAnswer.setError(null);
        }

        startTimer(timerSecondsSetting * 1000L);
    }

    private List<String> getWrongTranslations(String correctTranslation, int neededCount) {
        List<String> wrongAnswers = new ArrayList<>();
        List<Word> shuffled = new ArrayList<>(allLoadedWords);
        Collections.shuffle(shuffled);
        for (Word word : shuffled) {
            if (!word.getTranslation().equalsIgnoreCase(correctTranslation)) {
                wrongAnswers.add(word.getTranslation());
                if (wrongAnswers.size() == neededCount) {
                    break;
                }
            }
        }
        return wrongAnswers;
    }

    private void setupChoiceOptions(Word currentWord) {
        List<String> options = getWrongTranslations(currentWord.getTranslation(), 3);
        options.add(currentWord.getTranslation());
        Collections.shuffle(options);

        int normalBg = ContextCompat.getColor(requireContext(), R.color.color_neutral);
        int textColor = ContextCompat.getColor(requireContext(), R.color.textColorPrimary);

        for (int i = 0; i < optionButtons.length; i++) {
            Button btn = optionButtons[i];
            btn.setText(options.get(i));
            btn.setEnabled(true);
            btn.setBackgroundTintList(ColorStateList.valueOf(normalBg));
            btn.setTextColor(textColor);

            final String selectedOption = options.get(i);
            btn.setOnClickListener(v ->
                    checkChoiceAnswer(selectedOption, currentWord));
        }
    }

    private void checkChoiceAnswer(String selectedOption, Word currentWord) {
        if (isAnswered) return;
        isAnswered = true;
        cancelTimer();

        String correctOption = currentWord.getTranslation();
        int correctColor = ContextCompat.getColor(requireContext(), R.color.color_correct);
        int incorrectColor = ContextCompat.getColor(requireContext(), R.color.color_incorrect);

        for (Button btn : optionButtons) {
            btn.setEnabled(false);
            String btnText = btn.getText().toString();
            if (btnText.equalsIgnoreCase(correctOption)) {
                btn.setBackgroundTintList(ColorStateList.valueOf(correctColor));
                btn.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.white));
            }
            if (btnText.equalsIgnoreCase(selectedOption) &&
                    !selectedOption.equalsIgnoreCase(correctOption)) {
                btn.setBackgroundTintList(ColorStateList.valueOf(incorrectColor));
                btn.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.white));
            }
        }

        boolean isCorrect = selectedOption.equalsIgnoreCase(correctOption);
        sessionRecords.add(new WordResultRecord(currentWord, isCorrect));

        if (isCorrect) {
            correctCount++;
            tvUserAnswer.setText(R.string.feedback_correct);
            tvUserAnswer.setTextColor(correctColor);
            tvUserAnswer.setVisibility(View.VISIBLE);
            setButtonState(true, R.color.color_correct, android.R.color.white);
        } else {
            wrongCount++;
            tvUserAnswer.setText(R.string.feedback_incorrect);
            tvUserAnswer.setTextColor(incorrectColor);
            tvUserAnswer.setVisibility(View.VISIBLE);
            setButtonState(true, R.color.color_incorrect, android.R.color.white);
        }
    }

    private void checkInputAnswer() {
        if (isAnswered) return;

        String userAnswer = etAnswer.getText() != null ?
                etAnswer.getText().toString().trim() : "";

        if (userAnswer.isEmpty()) {
            tilAnswer.setError("Введіть відповідь!");
            return;
        }

        isAnswered = true;
        cancelTimer();

        Word currentWord = wordList.get(currentIndex);
        layoutInput.setVisibility(View.GONE);

        tvUserAnswer.setVisibility(View.VISIBLE);
        tvUserAnswer.setText(getString(R.string.label_user_answer, userAnswer));

        tvCorrectAnswer.setVisibility(View.VISIBLE);
        tvCorrectAnswer.setText(getString(R.string.label_correct_answer,
                currentWord.getTranslation()));

        boolean isCorrect = userAnswer.equalsIgnoreCase(currentWord.getTranslation());
        sessionRecords.add(new WordResultRecord(currentWord, isCorrect));

        if (isCorrect) {
            correctCount++;
            tvUserAnswer.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_correct));
            setButtonState(true, R.color.color_correct, android.R.color.white);
        } else {
            wrongCount++;
            tvUserAnswer.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_incorrect));
            setButtonState(true, R.color.color_incorrect, android.R.color.white);
        }
    }

    private void onTimeOut() {
        if (isAnswered || !isAdded()) return;
        isAnswered = true;
        wrongCount++;

        Word currentWord = wordList.get(currentIndex);
        sessionRecords.add(new WordResultRecord(currentWord, false));

        Toast.makeText(requireContext(), R.string.time_out_msg, Toast.LENGTH_SHORT).show();

        if (MODE_CHOICE.equals(mode)) {
            int correctColor = ContextCompat.getColor(requireContext(), R.color.color_correct);
            for (Button btn : optionButtons) {
                btn.setEnabled(false);
                if (btn.getText().toString().equalsIgnoreCase(currentWord.getTranslation())) {
                    btn.setBackgroundTintList(ColorStateList.valueOf(correctColor));
                    btn.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.white));
                }
            }
        } else {
            layoutInput.setVisibility(View.GONE);
            tvUserAnswer.setVisibility(View.VISIBLE);
            tvUserAnswer.setText(R.string.time_out_msg);
            tvUserAnswer.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_incorrect));

            tvCorrectAnswer.setVisibility(View.VISIBLE);
            tvCorrectAnswer.setText(getString(R.string.label_correct_answer,
                    currentWord.getTranslation()));
        }

        setButtonState(true, R.color.color_incorrect, android.R.color.white);
    }

    private void setButtonState(boolean enabled, int bgColorRes, int textColorRes) {
        btnContinue.setEnabled(enabled);
        btnContinue.setBackgroundTintList(ColorStateList.valueOf(
                ContextCompat.getColor(requireContext(), bgColorRes)));
        btnContinue.setTextColor(ContextCompat.getColor(requireContext(), textColorRes));
    }

    private void goToNextQuestion() {
        currentIndex++;
        loadQuestion();
    }

    private void startTimer(long durationMillis) {
        cancelTimer();
        timer = new CountDownTimer(durationMillis, 1000) {
            @Override
            public void onTick(long millisUntilFinished) {
                if (!isAdded()) return;
                timeRemainingMillis = millisUntilFinished;
                int seconds = (int) (millisUntilFinished / 1000);
                tvTimer.setText(String.format(Locale.getDefault(),
                        getString(R.string.timer_format), seconds));
            }

            @Override
            public void onFinish() {
                if (!isAdded()) return;
                tvTimer.setText("00:00");
                onTimeOut();
            }
        }.start();
    }

    private void cancelTimer() {
        if (timer != null) {
            timer.cancel();
            timer = null;
        }
    }

    // --- Перманентне завершення тесту та збереження статистики ---

    private void finishTestNow() {
        if (isTestFinished) return;
        isTestFinished = true;
        cancelTimer();

        // Ховаємо робочі елементи тесту, показуємо картку підсумків
        btnFinishEarly.setVisibility(View.GONE);
        tvTimer.setVisibility(View.GONE);
        btnContinue.setVisibility(View.GONE);
        tvUserAnswer.setVisibility(View.GONE);
        tvCorrectAnswer.setVisibility(View.GONE);
        scrollContent.setVisibility(View.GONE);
        layoutResultContainer.setVisibility(View.VISIBLE);

        int total = wordList.size();
        int percent = (total > 0) ? Math.round((correctCount * 100f) / total) : 0;

        tvResultPercent.setText(percent + "%");
        tvResultCorrectCount.setText(String.valueOf(correctCount));
        tvResultWrongCount.setText(String.valueOf(wrongCount));
        tvResultTotalCount.setText(String.valueOf(total));

        saveStatisticsToFirestore();
    }

    private void saveStatisticsToFirestore() {
        if (sessionRecords.isEmpty()) {
            tvSyncStatus.setText("Немає відповідей для збереження в статистику.");
            return;
        }

        tvSyncStatus.setText("Збереження результатів у хмару...");
        FirebaseAuth auth = FirebaseAuth.getInstance();
        FirebaseUser user = auth.getCurrentUser();

        if (user == null) {
            // Лінивий анонімний вхід лише при першому збереженні статистики гостя
            auth.signInAnonymously()
                    .addOnSuccessListener(authResult -> {
                        if (isAdded() && authResult.getUser() != null) {
                            writeRecordsBatch(authResult.getUser());
                        }
                    })
                    .addOnFailureListener(e -> {
                        if (!isAdded()) return;
                        Log.e(TAG, "Помилка анонімної авторизації", e);
                        tvSyncStatus.setText("Не вдалося створити гостьову сесію (офлайн).");
                    });
        } else {
            writeRecordsBatch(user);
        }
    }

    private void writeRecordsBatch(@NonNull FirebaseUser user) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        WriteBatch batch = db.batch();

        String langCode = (language != null) ? language.toLowerCase(Locale.ROOT) : "en";

        for (WordResultRecord record : sessionRecords) {
            String docId = langCode + "_" + record.word.getOriginal().toLowerCase(Locale.ROOT);
            Map<String, Object> updates = new HashMap<>();
            updates.put("original", record.word.getOriginal());
            updates.put("translation", record.word.getTranslation());
            updates.put("language", langCode);
            updates.put("lastPracticed", System.currentTimeMillis());

            if (record.isCorrect) {
                updates.put("correctCount", FieldValue.increment(1));
            } else {
                updates.put("wrongCount", FieldValue.increment(1));
            }

            batch.set(
                    db.collection("users")
                            .document(user.getUid())
                            .collection("learned_words")
                            .document(docId),
                    updates,
                    SetOptions.merge()
            );
        }

        batch.commit()
                .addOnSuccessListener(unused -> {
                    if (!isAdded()) return;
                    String accountLabel = user.isAnonymous() ? "гостьовий профіль" : user.getEmail();
                    tvSyncStatus.setText("Збережено у хмару (" + accountLabel + ")");
                })
                .addOnFailureListener(e -> {
                    if (!isAdded()) return;
                    Log.e(TAG, "Помилка збереження статистики", e);
                    tvSyncStatus.setText("Не вдалося зберегти в хмару (офлайн-режим).");
                });
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        cancelTimer();
        outState.putParcelableArrayList("allLoadedWords", new ArrayList<>(allLoadedWords));
        outState.putParcelableArrayList("wordList", new ArrayList<>(wordList));
        outState.putInt("currentIndex", currentIndex);
        outState.putInt("correctCount", correctCount);
        outState.putInt("wrongCount", wrongCount);
        outState.putLong("timeRemaining", timeRemainingMillis);
        outState.putBoolean("isAnswered", isAnswered);
        outState.putBoolean("isFromCloud", isFromCloud);
    }

    private void restoreState(Bundle savedInstanceState) {
        ArrayList<Word> savedAll = savedInstanceState.getParcelableArrayList("allLoadedWords");
        if (savedAll != null) allLoadedWords = savedAll;

        ArrayList<Word> savedList = savedInstanceState.getParcelableArrayList("wordList");
        if (savedList != null) wordList = savedList;

        currentIndex = savedInstanceState.getInt("currentIndex", 0);
        correctCount = savedInstanceState.getInt("correctCount", 0);
        wrongCount = savedInstanceState.getInt("wrongCount", 0);
        timeRemainingMillis = savedInstanceState.getLong("timeRemaining", timerSecondsSetting * 1000L);
        isAnswered = savedInstanceState.getBoolean("isAnswered", false);
        isFromCloud = savedInstanceState.getBoolean("isFromCloud", true);

        cardOfflineWarning.setVisibility(isFromCloud ? View.GONE : View.VISIBLE);

        if (!wordList.isEmpty()) {
            loadQuestion();
        } else {
            DictionaryLoader.getInstance().loadWords(requireContext(), language, this);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        cancelTimer();
        DictionaryLoader.getInstance().cancelCurrentTask();
    }
}