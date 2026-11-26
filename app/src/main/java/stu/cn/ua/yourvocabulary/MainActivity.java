package stu.cn.ua.yourvocabulary;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.FragmentManager;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.GoogleAuthProvider;

import stu.cn.ua.yourvocabulary.fragments.NavigationRouter;
import stu.cn.ua.yourvocabulary.fragments.ProfileFragment;
import stu.cn.ua.yourvocabulary.fragments.SettingsFragment;
import stu.cn.ua.yourvocabulary.fragments.TestFragment;
import stu.cn.ua.yourvocabulary.fragments.TestTypeFragment;

public class MainActivity extends AppCompatActivity implements NavigationRouter {

    private static final String TAG = "MainActivity";
    private static final String PREFS_NAME = "app_prefs";
    private static final String KEY_WELCOME_SHOWN = "welcome_dialog_shown";

    private FirebaseAuth auth;
    private GoogleSignInClient googleSignInClient;

    private final ActivityResultLauncher<Intent> welcomeGoogleSignInLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    Task<GoogleSignInAccount> task = GoogleSignIn.getSignedInAccountFromIntent(result.getData());
                    try {
                        GoogleSignInAccount account = task.getResult(ApiException.class);
                        if (account != null && account.getIdToken() != null) {
                            AuthCredential credential = GoogleAuthProvider.getCredential(account.getIdToken(), null);
                            auth.signInWithCredential(credential)
                                    .addOnSuccessListener(authResult ->
                                            Toast.makeText(this,
                                                    "Вітаємо, " + account.getDisplayName() + "!",
                                                    Toast.LENGTH_SHORT).show())
                                    .addOnFailureListener(e ->
                                            Toast.makeText(this,
                                                    "Помилка входу: " + e.getMessage(),
                                                    Toast.LENGTH_SHORT).show());
                        }
                    } catch (ApiException e) {
                        Log.e(TAG, "Welcome Google sign in failed", e);
                        Toast.makeText(this, "Вхід скасовано або виникла помилка", Toast.LENGTH_SHORT).show();
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.fragmentContainer),
                (v, insets) -> {
                    Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                    v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
                    return insets;
                });

        auth = FirebaseAuth.getInstance();

        GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(getString(R.string.default_web_client_id))
                .requestEmail()
                .build();
        googleSignInClient = GoogleSignIn.getClient(this, gso);

        if (savedInstanceState == null) {
            getSupportFragmentManager()
                    .beginTransaction()
                    .add(R.id.fragmentContainer, new SettingsFragment())
                    .commit();

            checkAndShowFirstLaunchDialog();
        }
    }

    private void checkAndShowFirstLaunchDialog() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        boolean alreadyShown = prefs.getBoolean(KEY_WELCOME_SHOWN, false);

        if (!alreadyShown && auth.getCurrentUser() == null) {
            prefs.edit().putBoolean(KEY_WELCOME_SHOWN, true).apply();

            android.view.View dialogView = getLayoutInflater().inflate(R.layout.dialog_welcome_auth, null);
            AlertDialog dialog = new AlertDialog.Builder(this)
                    .setView(dialogView)
                    .setCancelable(false)
                    .create();

            if (dialog.getWindow() != null) {
                dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            }

            dialogView.findViewById(R.id.btnDialogGoogleSignIn).setOnClickListener(v -> {
                dialog.dismiss();
                Intent signInIntent = googleSignInClient.getSignInIntent();
                welcomeGoogleSignInLauncher.launch(signInIntent);
            });

            dialogView.findViewById(R.id.btnDialogGuestSignIn).setOnClickListener(v -> dialog.dismiss());

            dialog.show();
        }
    }

    @Override
    public void openTestTypeScreen(String language, int questionCount, int timerSeconds) {
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer,
                        TestTypeFragment.newInstance(language, questionCount, timerSeconds))
                .addToBackStack(null)
                .commit();
    }

    @Override
    public void openTestScreen(String mode, String language, int questionCount, int timerSeconds) {
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer,
                        TestFragment.newInstance(mode, language, questionCount, timerSeconds))
                .addToBackStack(null)
                .commit();
    }

    @Override
    public void openProfileScreen() {
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer, new ProfileFragment())
                .addToBackStack(null)
                .commit();
    }

    @Override
    public void navigateBack() {
        getOnBackPressedDispatcher().onBackPressed();
    }

    @Override
    public void returnToSettings() {
        getSupportFragmentManager().popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
    }
}