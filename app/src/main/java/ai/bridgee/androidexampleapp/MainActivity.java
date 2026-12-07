package ai.bridgee.androidexampleapp;

import android.os.Bundle;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.FirebaseApp;
import com.google.firebase.analytics.FirebaseAnalytics;
import java.util.EnumMap;
import ai.bridgee.android.sdk.AnalyticsProvider;
import ai.bridgee.android.sdk.BridgeeSDK;
import ai.bridgee.android.sdk.MatchBundle;
import ai.bridgee.android.sdk.MatchResponse;
import ai.bridgee.android.sdk.ResponseCallback;

/** Minimal host integration for the public Maven Central SDK, without personal data. */
public class MainActivity extends AppCompatActivity {
    private CheckBox consentCheckBox;
    private CheckBox nativeGoogleCheckBox;
    private Button sendButton;
    private TextView resultText;
    private FirebaseAnalytics firebaseAnalytics;
    private BridgeeSDK bridgeeSDK;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        consentCheckBox = findViewById(R.id.consentCheckBox);
        nativeGoogleCheckBox = findViewById(R.id.nativeGoogleCheckBox);
        sendButton = findViewById(R.id.sendButton);
        resultText = findViewById(R.id.resultText);
        ((TextView) findViewById(R.id.modeText)).setText(BuildConfig.BRIDGEE_DRY_RUN
                ? R.string.mode_dry_run : R.string.mode_live);
        // FirebaseInitProvider initializes Firebase only when the customer's config is present.
        if (!FirebaseApp.getApps(this).isEmpty()) {
            firebaseAnalytics = FirebaseAnalytics.getInstance(this);
            firebaseAnalytics.setAnalyticsCollectionEnabled(false);
        }
        AnalyticsProvider provider = new AnalyticsProvider() {
            @Override public void logEvent(String name, Bundle params) {
                if (firebaseAnalytics != null && consentCheckBox.isChecked()) {
                    firebaseAnalytics.logEvent(name, params);
                }
            }
            @Override public void setUserProperty(String name, String value) {
                if (firebaseAnalytics != null && consentCheckBox.isChecked()) {
                    firebaseAnalytics.setUserProperty(name, value);
                }
            }
        };
        // getInstance keeps a provider across Activity recreation. An independent instance avoids
        // retaining an obsolete Activity; SDK installation identity and delivery dedupe are persistent.
        bridgeeSDK = BridgeeSDK.create(getApplicationContext(), provider,
                BuildConfig.BRIDGEE_TENANT_ID, BuildConfig.BRIDGEE_TENANT_KEY,
                BuildConfig.BRIDGEE_DRY_RUN);
        consentCheckBox.setOnCheckedChangeListener((button, checked) -> updateFirebaseConsent());
        sendButton.setOnClickListener(button -> requestAttribution());
    }

    private void updateFirebaseConsent() {
        if (firebaseAnalytics == null) return;
        boolean collect = consentCheckBox.isChecked() && !BuildConfig.BRIDGEE_DRY_RUN;
        EnumMap<FirebaseAnalytics.ConsentType, FirebaseAnalytics.ConsentStatus> consent =
                new EnumMap<>(FirebaseAnalytics.ConsentType.class);
        consent.put(FirebaseAnalytics.ConsentType.ANALYTICS_STORAGE, collect
                ? FirebaseAnalytics.ConsentStatus.GRANTED : FirebaseAnalytics.ConsentStatus.DENIED);
        consent.put(FirebaseAnalytics.ConsentType.AD_STORAGE, FirebaseAnalytics.ConsentStatus.DENIED);
        firebaseAnalytics.setConsent(consent);
        firebaseAnalytics.setAnalyticsCollectionEnabled(collect);
    }

    private void requestAttribution() {
        boolean consent = consentCheckBox.isChecked();
        boolean preserveGoogle = nativeGoogleCheckBox.isChecked();
        // Guard before enabling analytics or attempting a real request with placeholder credentials.
        if (consent && !preserveGoogle && !BuildConfig.BRIDGEE_DRY_RUN
                && !liveConfigurationReady(BuildConfig.BRIDGEE_TENANT_ID,
                        BuildConfig.BRIDGEE_TENANT_KEY, firebaseAnalytics != null)) {
            resultText.setText(R.string.configuration_required);
            return;
        }
        updateFirebaseConsent();
        sendButton.setEnabled(false);
        resultText.setText(R.string.result_waiting);
        bridgeeSDK.firstOpenWithConsent(new MatchBundle(), consent, preserveGoogle,
                new ResponseCallback<MatchResponse>() {
                    @Override public void ok(MatchResponse response) {
                        runOnUiThread(() -> {
                            if (isFinishing() || isDestroyed()) return;
                            sendButton.setEnabled(true);
                            switch (response.getMatchState()) {
                                case "dry_run": resultText.setText(R.string.result_dry_run); break;
                                case "native_google_preserved": resultText.setText(R.string.result_native_google); break;
                                case "resolved": resultText.setText(getString(R.string.result_resolved,
                                        response.getUtmSource(), response.getUtmMedium(), response.getUtmCampaign())); break;
                                default: resultText.setText(R.string.result_unmatched);
                            }
                        });
                    }
                    @Override public void error(Exception error) {
                        runOnUiThread(() -> {
                            if (isFinishing() || isDestroyed()) return;
                            sendButton.setEnabled(true);
                            // Never display raw exceptions, credentials or request payloads.
                            resultText.setText("attribution_consent_required".equals(error.getMessage())
                                    ? R.string.consent_required : R.string.result_error);
                        });
                    }
                });
    }

    static boolean liveConfigurationReady(String id, String key, boolean firebaseConfigured) {
        return firebaseConfigured && id != null && key != null
                && !id.trim().isEmpty() && !key.trim().isEmpty()
                && !id.equals("example-tenant") && !key.equals("example-key");
    }
}
