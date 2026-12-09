**What this page does**

This page shows the keystores and truststores this SMP uses, together with the details of all contained certificates.
It only reads and displays; nothing is changed, except that the stores can be reloaded.

Each store is shown in its own tab. The tab label carries an "OK" badge if no problem was found, and a "!!!" badge otherwise.

* **Keystore** - the SMP key, configured with `smp.keystore.type`, `smp.keystore.path`, `smp.keystore.password`, `smp.keystore.key.alias` and `smp.keystore.key.password`. The private key is used to sign the service metadata responses and as the client certificate towards the SML.
* **Truststore** - configured with `smp.truststore.type`, `smp.truststore.path` and `smp.truststore.password`.
* **${DirectoryName} Keystore** and **${DirectoryName} Truststore** - the client certificate and truststore for the connection to the ${DirectoryName}. They are taken from the ${DirectoryName} client configuration (`pdclient.keystore.*` and `pdclient.truststore.*`) and are only shown if the ${DirectoryName} integration is enabled in the "SMP Settings".

**What is checked**

* Whether the store and the private key can be loaded with the configured path, alias and passwords. If not, the load error is shown.
* For the SMP keystore: whether it contains exactly one private key entry. Several key entries only cause a warning, because they may lead to issues with the SML communication.
* If the issuer of the key certificate is a known CA (e.g. the Peppol SMP CA G3, DBNAlliance or HR eDelivery), its name is shown. Outdated CAs like the Peppol G1 and G2 CAs are reported as deprecated, and the length of the certificate chain is compared with the length expected for that CA.
* For every certificate: subject, issuer, serial number, validity period, public key and signature algorithm. A certificate that is not yet valid or no longer valid is marked in its "Not before" or "Not after" row; otherwise the remaining validity is shown.

**Options**

* **Reload keystore** - loads the SMP keystore again with the current configuration values, e.g. after the keystore file was replaced. Cached REST responses are discarded, because they were signed with the previous key.
* **Reload truststore** - loads the SMP truststore again with the current configuration values.
* **Reload ${DirectoryName} configuration** - reloads the ${DirectoryName} client configuration. Only shown if the ${DirectoryName} integration is enabled.

**Before and after**

* "Reload keystore" and "Reload truststore" do not reload the configuration itself. If the configuration file was changed, use "Reload Configuration Sources" on the "SMP Configuration" page first.
* The "Tasks/Problems" page additionally warns about certificates that expire within the next 3 months.
