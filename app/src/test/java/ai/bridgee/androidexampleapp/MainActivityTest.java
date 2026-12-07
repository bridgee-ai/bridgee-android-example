package ai.bridgee.androidexampleapp;

import static org.junit.Assert.*;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

/** Calls the actual public SDK through the host UI; no Bridgee service is contacted. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {21, 34})
public class MainActivityTest {
    private String result(MainActivity activity) {
        return ((TextView) activity.findViewById(R.id.resultText)).getText().toString();
    }
    @Test public void startsWithoutFirebaseOrTenantSecretsAndRequiresConsent() {
        try (ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity activity = controller.get();
            assertFalse(((CheckBox) activity.findViewById(R.id.consentCheckBox)).isChecked());
            activity.findViewById(R.id.sendButton).performClick();
            assertEquals(activity.getString(R.string.consent_required), result(activity));
            assertTrue(activity.findViewById(R.id.sendButton).isEnabled());
        }
    }
    @Test public void publicSdkReturnsDryRunWithoutInventingCampaign() {
        try (ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity activity = controller.get();
            ((CheckBox) activity.findViewById(R.id.consentCheckBox)).setChecked(true);
            activity.findViewById(R.id.sendButton).performClick();
            assertEquals(activity.getString(R.string.result_dry_run), result(activity));
            assertTrue(activity.findViewById(R.id.sendButton).isEnabled());
        }
    }
    @Test public void publicSdkPreservesNativeGoogle() {
        try (ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity activity = controller.get();
            ((CheckBox) activity.findViewById(R.id.consentCheckBox)).setChecked(true);
            ((CheckBox) activity.findViewById(R.id.nativeGoogleCheckBox)).setChecked(true);
            activity.findViewById(R.id.sendButton).performClick();
            assertEquals(activity.getString(R.string.result_native_google), result(activity));
        }
    }
    @Test public void deniedConsentWinsOverNativeGoogle() {
        try (ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity activity = controller.get();
            ((CheckBox) activity.findViewById(R.id.nativeGoogleCheckBox)).setChecked(true);
            activity.findViewById(R.id.sendButton).performClick();
            assertEquals(activity.getString(R.string.consent_required), result(activity));
        }
    }
    @Test public void revokedConsentBlocksNextAttempt() {
        try (ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity activity = controller.get();
            CheckBox consent = activity.findViewById(R.id.consentCheckBox);
            Button send = activity.findViewById(R.id.sendButton);
            consent.setChecked(true); send.performClick();
            assertEquals(activity.getString(R.string.result_dry_run), result(activity));
            consent.setChecked(false); send.performClick();
            assertEquals(activity.getString(R.string.consent_required), result(activity));
        }
    }
    @Test public void recreatedActivityUsesCurrentProviderAndStillRuns() {
        try (ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            controller.recreate();
            MainActivity activity = controller.get();
            ((CheckBox) activity.findViewById(R.id.consentCheckBox)).setChecked(true);
            activity.findViewById(R.id.sendButton).performClick();
            assertEquals(activity.getString(R.string.result_dry_run), result(activity));
        }
    }
    @Test public void realRequestsRequireFirebaseAndNonPlaceholderCredentials() {
        assertFalse(MainActivity.liveConfigurationReady("example-tenant", "example-key", true));
        assertFalse(MainActivity.liveConfigurationReady("tenant-test", "key-test", false));
        assertFalse(MainActivity.liveConfigurationReady(" ", "key-test", true));
        assertFalse(MainActivity.liveConfigurationReady("tenant-test", "", true));
        assertTrue(MainActivity.liveConfigurationReady("tenant-test", "key-test", true));
    }
}
