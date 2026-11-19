package stu.cn.ua.yourvocabulary.service;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import stu.cn.ua.yourvocabulary.Word;

public class DictionaryLoader {

    private static final String TAG = DictionaryLoader.class.getSimpleName();
    private static final String COLLECTION_WORDS = "words";
    private static final String DICTIONARY_FILE = "words.txt";

    private static DictionaryLoader instance;

    private final ExecutorService executorService;
    private final Handler mainHandler;
    private Future<?> currentFuture;
    private volatile boolean isCancelled = false;

    private DictionaryLoader() {
        this.executorService = Executors.newSingleThreadExecutor();
        this.mainHandler = new Handler(Looper.getMainLooper());
    }

    public static synchronized DictionaryLoader getInstance() {
        if (instance == null) {
            instance = new DictionaryLoader();
        }
        return instance;
    }

    public void loadWords(Context context, String language, LoadCallback callback) {
        cancelCurrentTask();
        isCancelled = false;

        Context appContext = context.getApplicationContext();
        String targetLanguage = (language != null) ? language : "EN";
        String firestoreLangCode = targetLanguage.toLowerCase(Locale.ROOT);

        mainHandler.post(callback::onLoadingStarted);

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        db.collection(COLLECTION_WORDS)
                .whereEqualTo("language", firestoreLangCode)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    if (isCancelled) return;

                    List<Word> cloudWords = new ArrayList<>();
                    for (QueryDocumentSnapshot document : queryDocumentSnapshots) {
                        Word word = document.toObject(Word.class);
                        if (word.getOriginal() != null && word.getTranslation() != null) {
                            cloudWords.add(word);
                        }
                    }

                    if (!cloudWords.isEmpty()) {
                        Collections.shuffle(cloudWords);
                        Log.d(TAG, "Завантажено з Firestore (" + firestoreLangCode + "): " + cloudWords.size() + " слів");
                        callback.onWordsLoaded(cloudWords, true);
                    } else {
                        Log.w(TAG, "У Firestore немає слів для '" + firestoreLangCode + "', перехід на локальний файл");
                        loadFromAssetsFallback(appContext, targetLanguage, callback);
                    }
                })
                .addOnFailureListener(e -> {
                    if (isCancelled) return;
                    Log.e(TAG, "Помилка завантаження з Firestore, використовуємо локальний words.txt", e);
                    loadFromAssetsFallback(appContext, targetLanguage, callback);
                });
    }

    private void loadFromAssetsFallback(Context appContext, String targetLanguage, LoadCallback callback) {
        currentFuture = executorService.submit(() -> {
            try {
                List<Word> filteredWords = new ArrayList<>();
                try (InputStream is = appContext.getAssets().open(DICTIONARY_FILE);
                     BufferedReader reader = new BufferedReader(
                             new InputStreamReader(is, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        if (Thread.currentThread().isInterrupted() || isCancelled) {
                            return;
                        }
                        line = line.trim();
                        if (line.isEmpty()) continue;

                        String[] parts = line.split(";");
                        if (parts.length == 3 && parts[0].equalsIgnoreCase(targetLanguage)) {
                            filteredWords.add(new Word(parts[1].trim(), parts[2].trim(), targetLanguage.toLowerCase(Locale.ROOT)));
                        }
                    }
                }

                Collections.shuffle(filteredWords);
                Log.d(TAG, "Завантажено з резервного " + DICTIONARY_FILE + ": " + filteredWords.size() + " слів");

                if (!isCancelled) {
                    mainHandler.post(() -> callback.onWordsLoaded(filteredWords, false));
                }
            } catch (Exception e) {
                Log.e(TAG, "Failed to load words from fallback file", e);
                if (!isCancelled) {
                    mainHandler.post(() -> callback.onLoadingError(
                            "Помилка читання словника: " + e.getMessage()));
                }
            }
        });
    }

    public void cancelCurrentTask() {
        isCancelled = true;
        if (currentFuture != null && !currentFuture.isDone()) {
            currentFuture.cancel(true);
        }
    }

    public interface LoadCallback {
        void onLoadingStarted();
        void onWordsLoaded(List<Word> words, boolean isFromCloud);
        void onLoadingError(String message);
    }
}