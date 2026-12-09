**What this page does**

This page tells the SML in advance that this SMP will use a new certificate from a certain date on.
The SML links the SMP ID to the certificate used for the registration, so a new certificate must be announced to the SML before it is used.
This is a custom extension of the BDMSL web service and only works with DomiSML implementations.

**What happens in the background**

1. The entered values are checked: the new certificate must be a PEM encoded X.509 certificate and must not be expired yet.
2. The SMP calls the operation "prepareChangeCertificate" of the BDMSL web service (management service URL of the selected SML plus `/bdmslservice`).
3. The connection is authenticated with the current certificate from the configured keystore.
4. The SML replaces the registered certificate with the new one at the migration date.
5. The result is shown on this page and written to the audit log.

This page does not change the keystore or any SMP setting.

**Options**

* **Certificate migration date** - the date on which the SML replaces the certificate, at 02:00 Brussels time. It must be in the future and within the validity period of the new certificate. If it is left empty, the "valid from" date (NotBefore) of the new certificate is used, which then must be in the future.
* **New public certificate** - the public part of the new certificate in PEM encoding, starting with `-----BEGIN CERTIFICATE-----` and ending with `-----END CERTIFICATE-----`. Never paste the private key here.

**Before and after**

* This page is only shown in the menu if the SML connection is enabled in the "SMP Settings", and it only works if an SML is selected there and a valid keystore is configured.
* This step must be done while the old certificate is still installed and valid. If the current certificate is already expired, the form is not shown; in that case contact the operator of your SML with your SMP ID, the new certificate and the requested exchange date. There is no generic contact point; **for the SML of the European Commission only**, the contact is EC-EDELIVERY-SUPPORT@ec.europa.eu.
* The certificate of this SMP is not exchanged automatically. At the migration date you must install the new key and certificate in the configured keystore (`smp.keystore.path`) yourself, and then either restart the SMP or use "Reload keystore" on the "Certificate Information" page.
* If the configuration property `smp.hredelivery.extension` is enabled, a warning is shown, because the Croatian AMS does not seem to offer this interface.
