**What this page does**

This page shows the same endpoints as the "Endpoint List", but grouped as a tree: service group, then document type, then process, then the endpoints of that process.
Each endpoint shows its transport profile, its validity and its endpoint URL, with the actions view, edit, copy, delete and "Perform SMP query on endpoint".
Each document type also offers a link that opens the public SMP response for that service group and document type in a new window.

The tree is paged by service group, and the search only looks at the service groups. Service groups without any document type are marked "This service group has no assigned endpoints!".

**Background and variants**

* Creating, editing, copying and deleting an endpoint works exactly as on the "Endpoint List" page, including all fields and checks; see the help there.
* Unlike the list, this page can clean up empty entries. A process without endpoints can be deleted with "Delete process", and a document type without processes with "Delete document type". These links are only shown for empty entries.
* Deleting a document type or a process updates the last modification date of the service group and, if the ${DirectoryName} automatic update is enabled and the participant has a business card, pushes the participant to the ${DirectoryName}.

**Before and after**

* At least one service group and one transport profile must exist before this page can be used.
* Use "List view" to switch to the "Endpoint List".
