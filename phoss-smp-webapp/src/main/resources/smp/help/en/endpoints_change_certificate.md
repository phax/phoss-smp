**What this page does**

This page replaces the certificate of many endpoints at once, e.g. when the certificate of the Access Point is renewed.
The list shows every distinct endpoint certificate with its details, together with the number of service groups and endpoints using it.
Click the edit icon of a certificate to replace it.

**What happens in the background**

1. Clicking "Save changes" starts a background job. Only one bulk change of certificates can run at a time; while one is running, a warning is shown and a second one is rejected.
2. Certificates are compared without the PEM header and without spaces, so the same certificate matches independent of its formatting.
3. The job replaces the old certificate in all endpoints of all service groups that use it. The new certificate is stored as entered.
4. The last modification date of each affected service group is updated, and cached REST responses are discarded (`smp.rest.cache.enabled`).
5. The page does not wait for the job. Use "Refresh" to see the new state of the list.

**Options**

* **Old certificate** - the certificate selected in the list; it is only displayed and cannot be changed.
* **New certificate** - the PEM encoded X.509 certificate to use instead. It is preset with the old certificate, must be a valid certificate and must differ from the old one.

There is no selection of service groups on this page: the certificate is always replaced in all service groups.

**Before and after**

* At least one service group must exist before this page can be used.
* Unlike a change on the "Endpoint List" page, the bulk change does not push the affected participants to the ${DirectoryName}.
* The change cannot be undone automatically.
