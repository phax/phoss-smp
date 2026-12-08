**What this page does**

This page changes the endpoint URL ("Endpoint Reference") of many endpoints at once, e.g. when the Access Point got a new address.
The list shows every distinct endpoint URL together with the number of service groups and endpoints using it. Endpoints without an endpoint URL are not listed.
Click the edit icon of a URL to replace it.

**What happens in the background**

1. Clicking "Save changes" starts a background job. Only one bulk change of endpoint URLs can run at a time; while one is running, a warning is shown and a second one is rejected.
2. The job replaces the old URL in all endpoints whose URL is exactly identical to it. There is no prefix or partial match.
3. The last modification date of each affected service group is updated, and cached REST responses are discarded (`smp.rest.cache.enabled`).
4. The page does not wait for the job. Use "Refresh" to see the new state of the list.

**Options**

* **Service group** - only shown if more than one service group uses the old URL. Either "All affected Service Groups" or a single service group, to change only its endpoints.
* **Old endpoint URL** - the URL to search for. It must be a valid URL.
* **New endpoint URL** - the URL to use instead. It is preset with the old URL, must be a valid URL and must differ from the old URL.

**Before and after**

* At least one service group must exist before this page can be used.
* Unlike a change on the "Endpoint List" page, the bulk change does not push the affected participants to the ${DirectoryName}.
* The change cannot be undone automatically.
