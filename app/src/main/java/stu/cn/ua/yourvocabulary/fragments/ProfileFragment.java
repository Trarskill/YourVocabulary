package stu.cn.ua.yourvocabulary.fragments;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import stu.cn.ua.yourvocabulary.R;

@SuppressWarnings("deprecation")
public class ProfileFragment extends Fragment {

    private static final String TAG = "ProfileFragment";

    private NavigationRouter router;
    private FirebaseAuth auth;
    private GoogleSignInClient googleSignInClient;

    private ProgressBar progressProfile;
    private TextView tvUserEmail, tvStatWordsCount, tvStatAccuracy, tvEmptyStats;
    private View btnGoogleSignIn;
    private Button btnLogout;
    private RecyclerView rvWordStats;
    private WordStatsAdapter adapter;

    private static class WordStatItem {
        final String original;
        final String translation;
        final String language;
        final long correctCount;
        final long wrongCount;

        WordStatItem(String original, String translation, String language,
                     long correctCount, long wrongCount) {
            this.original = original;
            this.translation = translation;
            this.language = language;
            this.correctCount = correctCount;
            this.wrongCount = wrongCount;
        }
    }

    private final ActivityResultLauncher<Intent> googleSignInLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    Task<GoogleSignInAccount> task = GoogleSignIn.getSignedInAccountFromIntent(result.getData());
                    try {
                        GoogleSignInAccount account = task.getResult(ApiException.class);
                        if (account != null && account.getIdToken() != null) {
                            firebaseAuthWithGoogle(account.getIdToken());
                        }
                    } catch (ApiException e) {
                        Log.e(TAG, "Google sign in failed", e);
                        Toast.makeText(requireContext(),
                                "Помилка входу через Google: " + e.getStatusCode(),
                                Toast.LENGTH_SHORT).show();
                    }
                }
            });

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
        return inflater.inflate(R.layout.fragment_profile, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        auth = FirebaseAuth.getInstance();

        GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(getString(R.string.default_web_client_id))
                .requestEmail()
                .build();
        googleSignInClient = GoogleSignIn.getClient(requireActivity(), gso);

        progressProfile = view.findViewById(R.id.progressProfile);
        tvUserEmail = view.findViewById(R.id.tvUserEmail);
        tvStatWordsCount = view.findViewById(R.id.tvStatWordsCount);
        tvStatAccuracy = view.findViewById(R.id.tvStatAccuracy);
        tvEmptyStats = view.findViewById(R.id.tvEmptyStats);
        btnGoogleSignIn = view.findViewById(R.id.btnGoogleSignIn);
        btnLogout = view.findViewById(R.id.btnLogout);
        rvWordStats = view.findViewById(R.id.rvWordStats);

        rvWordStats.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new WordStatsAdapter();
        rvWordStats.setAdapter(adapter);

        view.findViewById(R.id.btnBackFromProfile).setOnClickListener(v -> router.navigateBack());
        btnGoogleSignIn.setOnClickListener(v -> startGoogleSignIn());
        btnLogout.setOnClickListener(v -> signOut());

        updateUIAndLoadStats();
    }

    private void startGoogleSignIn() {
        Intent signInIntent = googleSignInClient.getSignInIntent();
        googleSignInLauncher.launch(signInIntent);
    }

    private void firebaseAuthWithGoogle(String idToken) {
        progressProfile.setVisibility(View.VISIBLE);
        AuthCredential credential = GoogleAuthProvider.getCredential(idToken, null);
        FirebaseUser currentUser = auth.getCurrentUser();

        if (currentUser != null && currentUser.isAnonymous()) {
            currentUser.linkWithCredential(credential)
                    .addOnSuccessListener(authResult -> {
                        progressProfile.setVisibility(View.GONE);
                        Toast.makeText(requireContext(), "Акаунт успішно прив'язано!", Toast.LENGTH_SHORT).show();
                        updateUIAndLoadStats();
                    })
                    .addOnFailureListener(e -> {
                        auth.signInWithCredential(credential)
                                .addOnSuccessListener(res -> {
                                    progressProfile.setVisibility(View.GONE);
                                    updateUIAndLoadStats();
                                })
                                .addOnFailureListener(err -> {
                                    progressProfile.setVisibility(View.GONE);
                                    Toast.makeText(requireContext(), "Помилка входу: " + err.getMessage(), Toast.LENGTH_SHORT).show();
                                });
                    });
        } else {
            auth.signInWithCredential(credential)
                    .addOnSuccessListener(authResult -> {
                        progressProfile.setVisibility(View.GONE);
                        updateUIAndLoadStats();
                    })
                    .addOnFailureListener(e -> {
                        progressProfile.setVisibility(View.GONE);
                        Toast.makeText(requireContext(), "Помилка входу: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    });
        }
    }

    private void signOut() {
        auth.signOut();
        googleSignInClient.signOut().addOnCompleteListener(task -> {
            if (isAdded()) {
                Toast.makeText(requireContext(), "Ви вийшли з облікового запису", Toast.LENGTH_SHORT).show();
                updateUIAndLoadStats();
            }
        });
    }

    private void updateUIAndLoadStats() {
        FirebaseUser user = auth.getCurrentUser();

        if (user == null) {
            tvUserEmail.setText("Гостьовий режим (не авторизовано)");
            btnGoogleSignIn.setVisibility(View.VISIBLE);
            btnLogout.setVisibility(View.GONE);
            tvStatWordsCount.setText("0");
            tvStatAccuracy.setText("0%");
            tvEmptyStats.setVisibility(View.VISIBLE);
            rvWordStats.setVisibility(View.GONE);
            return;
        }

        if (user.isAnonymous()) {
            tvUserEmail.setText("Гостьовий профіль (дані тимчасові)");
            btnGoogleSignIn.setVisibility(View.VISIBLE);
            btnLogout.setVisibility(View.GONE);
        } else {
            String displayName = (user.getDisplayName() != null && !user.getDisplayName().isEmpty())
                    ? user.getDisplayName() + " (" + user.getEmail() + ")"
                    : user.getEmail();
            tvUserEmail.setText(displayName);
            btnGoogleSignIn.setVisibility(View.GONE);
            btnLogout.setVisibility(View.VISIBLE);
        }

        loadUserWordStats(user.getUid());
    }

    private void loadUserWordStats(String uid) {
        progressProfile.setVisibility(View.VISIBLE);
        FirebaseFirestore.getInstance()
                .collection("users")
                .document(uid)
                .collection("learned_words")
                .get()
                .addOnSuccessListener(snapshots -> {
                    if (!isAdded()) return;
                    progressProfile.setVisibility(View.GONE);

                    List<WordStatItem> items = new ArrayList<>();
                    long totalCorrect = 0;
                    long totalWrong = 0;

                    for (QueryDocumentSnapshot doc : snapshots) {
                        String orig = doc.getString("original");
                        String trans = doc.getString("translation");
                        String lang = doc.getString("language");
                        Long corr = doc.getLong("correctCount");
                        Long wrg = doc.getLong("wrongCount");

                        long c = (corr != null) ? corr : 0;
                        long w = (wrg != null) ? wrg : 0;

                        if (orig != null && trans != null) {
                            items.add(new WordStatItem(orig, trans, lang != null ? lang : "en", c, w));
                            totalCorrect += c;
                            totalWrong += w;
                        }
                    }

                    tvStatWordsCount.setText(String.valueOf(items.size()));
                    long totalAttempts = totalCorrect + totalWrong;
                    int accuracy = (totalAttempts > 0)
                            ? Math.round((totalCorrect * 100f) / totalAttempts)
                            : 0;
                    tvStatAccuracy.setText(String.format(Locale.getDefault(), "%d%%", accuracy));

                    if (items.isEmpty()) {
                        tvEmptyStats.setVisibility(View.VISIBLE);
                        rvWordStats.setVisibility(View.GONE);
                    } else {
                        tvEmptyStats.setVisibility(View.GONE);
                        rvWordStats.setVisibility(View.VISIBLE);
                        adapter.setItems(items);
                    }
                })
                .addOnFailureListener(e -> {
                    if (!isAdded()) return;
                    progressProfile.setVisibility(View.GONE);
                    Log.e(TAG, "Помилка завантаження статистики", e);
                });
    }

    private static class WordStatsAdapter extends RecyclerView.Adapter<WordStatsAdapter.ViewHolder> {

        private final List<WordStatItem> items = new ArrayList<>();

        void setItems(List<WordStatItem> newItems) {
            items.clear();
            items.addAll(newItems);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_learned_word, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            WordStatItem item = items.get(position);
            holder.tvItemWord.setText(String.format("%s — %s", item.original, item.translation));
            holder.tvItemLang.setText(item.language.toUpperCase(Locale.ROOT));
            holder.tvItemScore.setText(String.format(Locale.getDefault(),
                    "✓ %d  |  ✕ %d", item.correctCount, item.wrongCount));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            final TextView tvItemWord;
            final TextView tvItemLang;
            final TextView tvItemScore;

            ViewHolder(@NonNull View itemView) {
                super(itemView);
                tvItemWord = itemView.findViewById(R.id.tvItemWord);
                tvItemLang = itemView.findViewById(R.id.tvItemLang);
                tvItemScore = itemView.findViewById(R.id.tvItemScore);
            }
        }
    }
}