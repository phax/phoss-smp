**What this page does**

This page changes the technical contact ("Technical Contact") of many endpoints at once, e.g. when the support page or the support email address of your organisation changed.
The list shows every distinct technical contact together with the number of service groups and endpoints using it. Endpoints without a technical contact are not listed.
Click the edit icon of a value to replace it.

**What happens in the background**

1. Clicking "Save changes" starts a background job. Only one bulk change of technical contacts can run at a time; while one is running, a warning is shown and a second one is rejected.
2. The job replaces the old value in all endpoints whose technical contact is exactly identical to it. There is no prefix or partial match.
3. The last modification date of each affected service group is updated, and cached REST responses are discarded (`smp.rest.cache.enabled`).
4. The page does not wait for the job. Use "Refresh" to see the new state of the list.

**Options**

* **Service group** - only shown if more than one service group uses the old value. Either "All affected Service Groups" or a single service group, to change only its endpoints.
* **Old technical contact URL** - the value to search for.
* **New technical contact URL** - the value to use instead. It is preset with the old value and must differ from it.

Unlike the endpoint URL, neither value is checked for being a valid URL, so an email address can be used as well.

**Before and after**

* At least one service group must exist before this page can be used.
* Unlike a change on the "Endpoint List" page, the bulk change does not push the affected participants to the ${DirectoryName}.
* The change cannot be undone automatically.
