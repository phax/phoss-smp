**What this page does**

This page enables or disables two-factor authentication (TOTP) for your own user.
With two-factor authentication enabled, after entering login name and password you additionally have to enter a one-time password from an authenticator app (e.g. Google Authenticator, Microsoft Authenticator or FreeOTP) to access the management GUI.

**How to enable it**

1. Click "Enable two-factor authentication". A new secret is created, but not yet active.
2. Scan the QR code with your authenticator app, or enter the shown secret key manually.
3. Enter the 6-digit code shown by the app and click "Confirm and enable". Only now is two-factor authentication active.
4. 10 recovery codes are shown. Store them in a safe place - they are shown only this one time. Each of them can be used once instead of a one-time password, if you have no access to your authenticator app.

"Cancel" discards a setup that was not yet confirmed.

**Options when it is enabled**

* **Disable two-factor authentication** - removes the secret and all recovery codes. From then on, login name and password are sufficient.
* **Create a new secret** - starts a new setup, e.g. for a new device. The previous secret and all recovery codes are discarded immediately, and two-factor authentication is not required until the new secret was confirmed.
* **Create new recovery codes** - creates 10 new recovery codes and shows them once. All previous recovery codes become invalid.

**Before and after**

* This page is only available if two-factor authentication is enabled in the configuration with `smp.totp.enabled = true` (default `false`). Changing this requires a restart.
* The name shown for this SMP in the authenticator app is configured with `smp.totp.issuer`; if it is not set, the application title is used.
* If `smp.totp.enabled` is switched off, existing setups are kept but not enforced.
* Two-factor authentication only applies to the management GUI, not to the REST API.
* If you lost both your authenticator app and your recovery codes, an administrator can reset your two-factor authentication on the page "Two-factor authentication of all users".
