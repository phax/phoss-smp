**What this page does**

This page lists all users that started or finished the setup of two-factor authentication (TOTP), and lets you reset it for a single user.
It is the recovery path if a user lost both the authenticator app and all recovery codes.

For each user the list shows:

* **User** - the login name and the user ID.
* **Enabled** - "yes" if the setup was confirmed and the second factor is required, "no (setup pending)" if the user started but did not yet confirm the setup.
* **Registration date** - when the user started the (last) setup.
* **Recovery codes** - the number of unused recovery codes.

**Options**

* **Reset** - deletes the secret and all recovery codes of that user immediately, without a further confirmation. The user can then log in with login name and password only, and may set up two-factor authentication again on the page "Two-factor Authentication".

**Before and after**

* This page is only available if two-factor authentication is enabled in the configuration with `smp.totp.enabled = true` (default `false`); changing this requires a restart. It is shown in the menu ("Administration" - "Security") only to members of the administrators user group.
* Users manage their own two-factor authentication on the page "Two-factor Authentication" in the "Administration" menu.
