**What this page does**

This page changes the activation date ("Not before") and the expiration date ("Not after") of all endpoints of one document type at once, e.g. when a document type version is to be phased out.
The list shows every document type used by endpoints, with the columns "Service Group Count" and "Endpoint Count".
Click the edit icon of a document type to change its endpoints.

**What happens in the background**

1. Clicking "Save changes" starts a background job. Only one bulk change of the service validity can run at a time; while one is running, a warning is shown and a second one is rejected.
2. The job changes all endpoints of the selected document type, across all processes and transport profiles, independent of their current dates.
3. Each of the two dates is either kept, set to the new value or removed, as selected.
4. The last modification date of each affected service group is updated, and cached REST responses are discarded (`smp.rest.cache.enabled`).
5. The page does not wait for the job. Use "Refresh" to see the new state of the list.

**Options**

* **Service group** - only shown if more than one service group uses the document type. Either "All affected Service Groups" or a single service group, to change only its endpoints.
* **Not before - action** - "Keep unchanged", "Set to the date below" or "Remove the date".
* **Not before** - the new activation date; only used with "Set to the date below".
* **Not after - action** - "Keep unchanged", "Set to the date below" or "Remove the date".
* **Not after** - the new expiration date; only used with "Set to the date below".

At least one of the two dates must be changed. If both are set, "Not before" must not be after "Not after".

**Before and after**

* At least one service group must exist before this page can be used.
* **The bulk change does fewer checks than the "Endpoint List" page.** It only checks the two dates entered here against each other. It does not check:
    * whether a newly set date conflicts with the date that is kept unchanged. E.g. setting "Not after" to a date before the existing "Not before" of an endpoint makes that endpoint never valid.
    * whether the validity periods of endpoints with the same service group, process and transport profile overlap afterwards. E.g. if an old and a new endpoint were valid one after the other, setting the same dates on both makes them overlap, and senders cannot tell which one to use.
* Check the result on the "Endpoint List" page. The "Tasks/Problems" page reports endpoints that are not yet active or no longer active.
* Unlike a change on the "Endpoint List" page, the bulk change does not push the affected participants to the ${DirectoryName}.
* The change cannot be undone automatically.
