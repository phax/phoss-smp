**What this page does**

This page checks the configuration and the data of this SMP and lists open tasks and potential problems.
It only reads and does not change anything. If nothing is found, it shows "Great job, no tasks or problems identified!".
Items marked "Error" need immediate action, items marked "Warning" should be looked at, items marked "Information" are only hints.

**What is checked**

"Soon" means within the next 3 months.

* **Default password** - the default administrator user still has its default password.
* **Public URL** - `smp.publicurl` is not set (warning) or is not a valid URL (error).
* **Debug and production mode** - `global.debug` is `true`, or `global.production` is not `true`.
* **Keystore** - the SMP keystore or its private key cannot be loaded, or a certificate of the key chain is not yet valid, expired or expires soon.
* **Truststore** - the configured truststore cannot be loaded, or one of its certificates is not yet valid, expired or expires soon. If no truststore path is configured, nothing is reported.
* **SML** - the SML connection is enabled but no SML is selected, or it is not enabled although "SML connection required" is set in the "SMP Settings".
* **SML registration** - if the SML connection is enabled, an SML is selected and `sml.smpid` is set, the SML is asked for the registration of this SMP. Reported are: the SML cannot be queried, this SMP is not registered, the SML holds no logical address, or the logical address differs from `sml.smp.hostname` (or `smp.publicurl`, if that is not set). Case and a trailing slash are ignored.
* **${DirectoryName}** - if the integration is enabled: an empty ${DirectoryName} hostname, a client keystore or truststore that cannot be loaded (including a missing `pdclient.keystore.type` or `pdclient.truststore.type`), and certificates that are not yet valid, expired or expire soon. If the integration is not enabled although "${DirectoryName} integration required" is set, this is reported as well.
* **Service groups** - this SMP contains no service group at all.
* **Per service group** - a service group without any service information, endpoints that use a transport profile which is neither a standard one nor defined on the "Transport Profiles" page, endpoints that are not yet active, no longer active or expire soon.
* **Endpoint certificates** - all endpoint certificates are checked once each, together with the number of endpoints using them: not parseable, not yet valid, expired or expiring soon.

**Before and after**

* The checks are performed every time the page is shown. With many service groups and endpoints this may take a moment.
* Only the SML registration check contacts a remote system. Its answer is reused for 1 hour, as long as the selected SML and `sml.smpid` stay the same.
