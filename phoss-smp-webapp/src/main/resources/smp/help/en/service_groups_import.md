**What this page does**

This page imports service groups with all their service information (endpoints) and redirects from an XML file, as created on the "Export" page.
If the ${DirectoryName} integration is enabled, the business cards contained in the file are imported as well; otherwise they are ignored.
Only files with the root attribute `version="1.0"` are accepted.

**What happens in the background**

1. The file is analysed first. Existing service groups and business cards are skipped, unless "Overwrite existing elements" is checked.
2. If the analysis reports any error (e.g. an unreadable element or a service group contained twice in the file), nothing is imported at all.
3. With overwrite, each existing service group is first deleted locally and then created again from the file. Its SML registration is kept.
4. New service groups are registered in the SML, if the SML connection is enabled in the "SMP Settings". If the SML registration fails, that service group is not created.
5. While the service groups are imported, the ${DirectoryName} automatic update is paused. Afterwards the imported business cards are created and pushed to the ${DirectoryName}, and the participants that received endpoints or redirects are pushed as well.

The import runs while the page is loading and uses parallel threads (configuration property `smp.sgimport.threadcount`, default 8). Every step is listed in the results box, together with the participant ID.

**Options**

* **File to import** - the XML file to import.
* **Overwrite existing elements** - if checked, all existing service information and redirects of the service groups contained in the file are deleted and replaced. If the ${DirectoryName} integration is enabled, existing business cards contained in the file are replaced too.
* **Owner of the new service groups** - only used if the owner stored in the file is not a known user of this SMP.
* **Dry run** - if checked, the file is only analysed and the actions that would be performed are shown. Nothing is changed - neither locally nor in the SML or the ${DirectoryName}.

**Before and after**

* Use "Dry run" first, especially together with "Overwrite existing elements".
* Overwriting cannot be undone. Deleting a service group also deletes its business card; if the file contains no business card for that participant, it is gone afterwards.
* The import is not transactional. An error after the analysis (e.g. while creating a service group) does not roll back the steps already performed. A service group that was deleted for overwriting and then fails to be created is missing afterwards.
