/*
 * Copyright (C) 2014-2026 Philip Helger and contributors
 * philip[at]helger[dot]com
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *         http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.helger.phoss.smp.ui.secure;

import java.util.Locale;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.Nonempty;
import com.helger.base.string.StringHelper;
import com.helger.base.url.URLHelper;
import com.helger.html.hc.html.forms.HCCheckBox;
import com.helger.html.hc.html.forms.HCEdit;
import com.helger.html.hc.html.textlevel.HCA;
import com.helger.html.hc.impl.HCNodeList;
import com.helger.peppol.sml.ISMLInfo;
import com.helger.phoss.smp.ESMPRESTType;
import com.helger.phoss.smp.app.CSMP;
import com.helger.phoss.smp.app.SMPWebAppConfiguration;
import com.helger.phoss.smp.config.SMPServerConfiguration;
import com.helger.phoss.smp.domain.SMPMetaManager;
import com.helger.phoss.smp.security.SMPKeyManager;
import com.helger.phoss.smp.settings.ISMPSettings;
import com.helger.phoss.smp.settings.SMPSettings;
import com.helger.phoss.smp.ui.AbstractSMPWebPageSimpleForm;
import com.helger.phoss.smp.ui.secure.hc.HCSMLSelect;
import com.helger.photon.bootstrap5.card.BootstrapCard;
import com.helger.photon.bootstrap5.card.BootstrapCardBody;
import com.helger.photon.bootstrap5.form.BootstrapForm;
import com.helger.photon.bootstrap5.form.BootstrapFormGroup;
import com.helger.photon.bootstrap5.form.BootstrapViewForm;
import com.helger.photon.core.EPhotonCoreText;
import com.helger.photon.core.form.FormErrorList;
import com.helger.photon.core.form.RequestField;
import com.helger.photon.core.form.RequestFieldBoolean;
import com.helger.photon.uicore.page.EWebPageSimpleFormAction;
import com.helger.photon.uicore.page.WebPageExecutionContext;
import com.helger.url.SimpleURL;
import com.helger.url.validate.URLValidator;

/**
 * This page lets you edit the SMP settings on the fly.
 * 
 * @author Philip Helger
 */
public final class PageSecureSMPSettings extends AbstractSMPWebPageSimpleForm <ISMPSettings>
{
  private static final String FIELD_SMP_REST_WRITABLE_API_DISABLED = "smprwad";

  private static final String FIELD_SML_ACTIVE = "smla";
  private static final String FIELD_SML_REQUIRED = "smln";
  private static final String FIELD_SML_INFO = "smlinfo";

  private static final String FIELD_SMP_DIRECTORY_INTEGRATION_ENABLED = "smppdie";
  private static final String FIELD_SML_DIRECTORY_INTEGRATION_REQUIRED = "smppdin";
  private static final String FIELD_SMP_DIRECTORY_INTEGRATION_AUTO_UPDATE = "smppdiau";
  private static final String FIELD_SMP_DIRECTORY_HOSTNAME = "smppdh";

  private static final String FIELD_UI_EXTENDED_HELP_ENABLED = "uiexthelp";

  public PageSecureSMPSettings (@NonNull @Nonempty final String sID)
  {
    super (sID, "SMP Settings");
  }

  @Override
  protected ISMPSettings getObject (@NonNull final WebPageExecutionContext aWPEC)
  {
    return SMPMetaManager.getSettings ();
  }

  @Override
  protected void showObject (@NonNull final WebPageExecutionContext aWPEC, @NonNull final ISMPSettings aObject)
  {
    final Locale aDisplayLocale = aWPEC.getDisplayLocale ();
    final HCNodeList aNodeList = aWPEC.getNodeList ();
    final String sDirectoryName = SMPWebAppConfiguration.getDirectoryName ();
    final ISMLInfo aSmlInfo = aObject.getSMLInfo ();

    final boolean bIsPeppol = SMPServerConfiguration.getRESTType () == ESMPRESTType.PEPPOL;
    final boolean bIsOldSml = bIsPeppol && CSMP.isOldPeppolSml (aSmlInfo);

    {
      final BootstrapCard aCard = aNodeList.addAndReturnChild (new BootstrapCard ());
      aCard.createAndAddHeader ().addChild ("REST API");
      final BootstrapCardBody aCardBody = aCard.createAndAddBody ();

      final BootstrapViewForm aTable = aCardBody.addAndReturnChild (new BootstrapViewForm ());
      aTable.addFormGroup (new BootstrapFormGroup ().setLabel ("REST writable API disabled?")
                                                    .setCtrl (EPhotonCoreText.getYesOrNo (aObject.isRESTWritableAPIDisabled (),
                                                                                          aDisplayLocale)));
    }

    {
      final BootstrapCard aCard = aNodeList.addAndReturnChild (new BootstrapCard ());
      aCard.createAndAddHeader ().addChild ("SMK/SML");
      final BootstrapCardBody aCardBody = aCard.createAndAddBody ();

      final BootstrapViewForm aTable = aCardBody.addAndReturnChild (new BootstrapViewForm ());
      aTable.addFormGroup (new BootstrapFormGroup ().setLabel ("SML connection required?")
                                                    .setCtrl (EPhotonCoreText.getYesOrNo (aObject.isSMLRequired (),
                                                                                          aDisplayLocale)));
      aTable.addFormGroup (new BootstrapFormGroup ().setLabel ("SML connection enabled?")
                                                    .setCtrl (EPhotonCoreText.getYesOrNo (aObject.isSMLEnabled (),
                                                                                          aDisplayLocale)));

      aTable.addFormGroup (new BootstrapFormGroup ().setLabel ("SML to be used")
                                                    .setCtrl (aSmlInfo == null ? em ("none")
                                                                               : HCSMLSelect.getDisplayNameNode (aSmlInfo))
                                                    .setHelpText (bIsOldSml ? div (badgeDanger ("You are still using an old Peppol SML based on the European Comission SMK/SML offering. Please modify it."))
                                                                            : null,
                                                                  bIsOldSml ? div ("Details on the Peppol SML Insourcing 2026 can be found in ").addChild (a ().setHref (new SimpleURL ("https://github.com/phax/phoss-smp/discussions/445"))
                                                                                                                                                               .setTargetBlank ()
                                                                                                                                                               .addChild ("GitHub Discussions"))
                                                                            : null));
    }

    {
      final BootstrapCard aCard = aNodeList.addAndReturnChild (new BootstrapCard ());
      aCard.createAndAddHeader ().addChild (sDirectoryName);
      final BootstrapCardBody aCardBody = aCard.createAndAddBody ();

      final BootstrapViewForm aTable = aCardBody.addAndReturnChild (new BootstrapViewForm ());
      aTable.addFormGroup (new BootstrapFormGroup ().setLabel (sDirectoryName + " integration required?")
                                                    .setCtrl (EPhotonCoreText.getYesOrNo (aObject.isDirectoryIntegrationRequired (),
                                                                                          aDisplayLocale)));
      aTable.addFormGroup (new BootstrapFormGroup ().setLabel (sDirectoryName + " integration enabled?")
                                                    .setCtrl (EPhotonCoreText.getYesOrNo (aObject.isDirectoryIntegrationEnabled (),
                                                                                          aDisplayLocale)));
      aTable.addFormGroup (new BootstrapFormGroup ().setLabel (sDirectoryName + " integration automatic update?")
                                                    .setCtrl (EPhotonCoreText.getYesOrNo (aObject.isDirectoryIntegrationAutoUpdate (),
                                                                                          aDisplayLocale)));
      aTable.addFormGroup (new BootstrapFormGroup ().setLabel (sDirectoryName + " hostname")
                                                    .setCtrl (HCA.createLinkedWebsite (aObject.getDirectoryHostName ())));
    }

    {
      final BootstrapCard aCard = aNodeList.addAndReturnChild (new BootstrapCard ());
      aCard.createAndAddHeader ().addChild ("User Interface");
      final BootstrapCardBody aCardBody = aCard.createAndAddBody ();

      final BootstrapViewForm aTable = aCardBody.addAndReturnChild (new BootstrapViewForm ());
      aTable.addFormGroup (new BootstrapFormGroup ().setLabel ("Show extended help texts by default?")
                                                    .setCtrl (EPhotonCoreText.getYesOrNo (aObject.isExtendedHelpEnabled (),
                                                                                          aDisplayLocale)));
    }
  }

  @Override
  protected void validateAndSaveInputParameters (@NonNull final WebPageExecutionContext aWPEC,
                                                 @NonNull final ISMPSettings aObject,
                                                 @NonNull final FormErrorList aFormErrors,
                                                 @NonNull final EWebPageSimpleFormAction eSimpleFormAction)
  {
    final String sDirectoryName = SMPWebAppConfiguration.getDirectoryName ();

    final boolean bRESTWritableAPIDisabled = aWPEC.params ()
                                                  .isCheckBoxChecked (FIELD_SMP_REST_WRITABLE_API_DISABLED,
                                                                      SMPSettings.DEFAULT_SMP_REST_WRITABLE_API_DISABLED);

    final boolean bSMLActive = aWPEC.params ().isCheckBoxChecked (FIELD_SML_ACTIVE, SMPSettings.DEFAULT_SML_ENABLED);
    final boolean bSMLRequired = aWPEC.params ()
                                      .isCheckBoxChecked (FIELD_SML_REQUIRED, SMPSettings.DEFAULT_SML_REQUIRED);
    final String sSMLInfoID = aWPEC.params ().getAsStringTrimmed (FIELD_SML_INFO);
    final ISMLInfo aSMLInfo = SMPMetaManager.getSMLInfoMgr ().getSMLInfoOfID (sSMLInfoID);

    final boolean bDirectoryIntegrationEnabled = aWPEC.params ()
                                                      .isCheckBoxChecked (FIELD_SMP_DIRECTORY_INTEGRATION_ENABLED,
                                                                          SMPSettings.DEFAULT_SMP_DIRECTORY_INTEGRATION_ENABLED);
    final boolean bDirectoryIntegrationRequired = aWPEC.params ()
                                                       .isCheckBoxChecked (FIELD_SML_DIRECTORY_INTEGRATION_REQUIRED,
                                                                           SMPSettings.DEFAULT_SMP_DIRECTORY_INTEGRATION_REQUIRED);
    final boolean bDirectoryIntegrationAutoUpdate = aWPEC.params ()
                                                         .isCheckBoxChecked (FIELD_SMP_DIRECTORY_INTEGRATION_AUTO_UPDATE,
                                                                             SMPSettings.DEFAULT_SMP_DIRECTORY_INTEGRATION_AUTO_UPDATE);
    final String sDirectoryHostName = aWPEC.params ().getAsStringTrimmed (FIELD_SMP_DIRECTORY_HOSTNAME);

    final boolean bExtendedHelpEnabled = aWPEC.params ()
                                              .isCheckBoxChecked (FIELD_UI_EXTENDED_HELP_ENABLED,
                                                                  SMPSettings.DEFAULT_SMP_UI_EXTENDED_HELP_ENABLED);

    if (bSMLActive && !SMPKeyManager.isKeyStoreValid ())
      aFormErrors.addFieldError (FIELD_SML_ACTIVE,
                                 "SML connection cannot be activated, because the configured keystore is invalid!");

    if (aSMLInfo == null)
    {
      if (bSMLActive)
        aFormErrors.addFieldError (FIELD_SML_INFO, "An SML configuration must be selected if SML is active.");
    }

    if (StringHelper.isEmpty (sDirectoryHostName))
    {
      if (bDirectoryIntegrationEnabled)
        aFormErrors.addFieldError (FIELD_SMP_DIRECTORY_HOSTNAME,
                                   sDirectoryName +
                                                                 " hostname may not be empty if " +
                                                                 sDirectoryName +
                                                                 " intergration is enabled.");
    }
    else
      if (!URLValidator.isValid (sDirectoryHostName) || URLHelper.getAsURI (sDirectoryHostName) == null)
        aFormErrors.addFieldError (FIELD_SMP_DIRECTORY_HOSTNAME, sDirectoryName + " hostname must be a valid URL.");

    if (aFormErrors.isEmpty ())
    {
      SMPMetaManager.getSettingsMgr ()
                    .updateSettings (bRESTWritableAPIDisabled,
                                     bDirectoryIntegrationEnabled,
                                     bDirectoryIntegrationRequired,
                                     bDirectoryIntegrationAutoUpdate,
                                     sDirectoryHostName,
                                     bSMLActive,
                                     bSMLRequired,
                                     aSMLInfo == null ? null : aSMLInfo.getID (),
                                     bExtendedHelpEnabled);
      aWPEC.postRedirectGetInternal (success ("The SMP settings were successfully saved."));
    }
  }

  @Override
  protected void showInputForm (@NonNull final WebPageExecutionContext aWPEC,
                                @NonNull final ISMPSettings aObject,
                                @NonNull final BootstrapForm aForm,
                                @NonNull final EWebPageSimpleFormAction eSimpleFormAction,
                                @NonNull final FormErrorList aFormErrors)
  {
    final String sDirectoryName = SMPWebAppConfiguration.getDirectoryName ();
    final Locale aDisplayLocale = aWPEC.getDisplayLocale ();
    final boolean bIsPeppol = SMPServerConfiguration.getRESTType () == ESMPRESTType.PEPPOL;
    final boolean bIsOldSml;
    if (bIsPeppol)
    {
      final ISMLInfo aSmlInfo = aObject.getSMLInfo ();
      bIsOldSml = CSMP.isOldPeppolSml (aSmlInfo);
    }
    else
    {
      bIsOldSml = false;
    }

    aForm.addChild (getUIHandler ().createDataGroupHeader ("REST API"));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("REST writable API disabled?")
                                                 .setCtrl (new HCCheckBox (new RequestFieldBoolean (FIELD_SMP_REST_WRITABLE_API_DISABLED,
                                                                                                    aObject.isRESTWritableAPIDisabled ())))
                                                 .setHelpText ("If this checkbox is checked, all writing REST APIs are disabled.")
                                                 .setErrorList (aFormErrors.getListOfField (FIELD_SMP_REST_WRITABLE_API_DISABLED)));

    aForm.addChild (getUIHandler ().createDataGroupHeader ("SMK/SML"));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("SML connection required?")
                                                 .setCtrl (new HCCheckBox (new RequestFieldBoolean (FIELD_SML_REQUIRED,
                                                                                                    aObject.isSMLRequired ())))
                                                 .setHelpText ("If this checkbox is checked, warnings are emitted if the SML connection is not enabled.")
                                                 .setErrorList (aFormErrors.getListOfField (FIELD_SML_REQUIRED)));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("SML connection enabled?")
                                                 .setCtrl (new HCCheckBox (new RequestFieldBoolean (FIELD_SML_ACTIVE,
                                                                                                    aObject.isSMLEnabled ())))
                                                 .setHelpText ("If this checkbox is checked, service group changes are propagated to the SML.")
                                                 .setErrorList (aFormErrors.getListOfField (FIELD_SML_ACTIVE)));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("SML configuration")
                                                 .setCtrl (new HCSMLSelect (new RequestField (FIELD_SML_INFO,
                                                                                              aObject.getSMLInfoID ()),
                                                                            aDisplayLocale,
                                                                            null))
                                                 .setHelpText (div ().addChild ("Select the SML to operate on. The list of available configurations can be ")
                                                                     .addChild (a (aWPEC.getLinkToMenuItem (CMenuSecure.MENU_SML_CONFIGURATION)).addChild ("customized"))
                                                                     .addChild ("."),
                                                               bIsOldSml ? div (badgeDanger ("You are still using an old Peppol SML based on the European Comission SMK/SML offering. Please modify it."))
                                                                         : null,
                                                               bIsOldSml ? div ("Details on the Peppol SML Insourcing 2026 can be found in ").addChild (a ().setHref (new SimpleURL ("https://github.com/phax/phoss-smp/discussions/445"))
                                                                                                                                                            .setTargetBlank ()
                                                                                                                                                            .addChild ("GitHub Discussions"))
                                                                         : null)
                                                 .setErrorList (aFormErrors.getListOfField (FIELD_SML_INFO)));

    aForm.addChild (getUIHandler ().createDataGroupHeader (sDirectoryName));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel (sDirectoryName + " integration required?")
                                                 .setCtrl (new HCCheckBox (new RequestFieldBoolean (FIELD_SML_DIRECTORY_INTEGRATION_REQUIRED,
                                                                                                    aObject.isDirectoryIntegrationRequired ())))
                                                 .setHelpText ("If this checkbox is checked, warnings are emitted if the " +
                                                               sDirectoryName +
                                                               " connection is not enabled.")
                                                 .setErrorList (aFormErrors.getListOfField (FIELD_SML_DIRECTORY_INTEGRATION_REQUIRED)));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel (sDirectoryName + " integration enabled?")
                                                 .setCtrl (new HCCheckBox (new RequestFieldBoolean (FIELD_SMP_DIRECTORY_INTEGRATION_ENABLED,
                                                                                                    aObject.isDirectoryIntegrationEnabled ())))
                                                 .setHelpText ("If this checkbox is checked, the " +
                                                               sDirectoryName +
                                                               " integration is enabled.")
                                                 .setErrorList (aFormErrors.getListOfField (FIELD_SMP_DIRECTORY_INTEGRATION_ENABLED)));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel (sDirectoryName + " integration automatic update?")
                                                 .setCtrl (new HCCheckBox (new RequestFieldBoolean (FIELD_SMP_DIRECTORY_INTEGRATION_AUTO_UPDATE,
                                                                                                    aObject.isDirectoryIntegrationAutoUpdate ())))
                                                 .setHelpText ("If the " +
                                                               sDirectoryName +
                                                               " integration is enabled and this checkbox is checked, all business card creations, modifications and deletions are automatically pushed to the " +
                                                               sDirectoryName +
                                                               " server.")
                                                 .setErrorList (aFormErrors.getListOfField (FIELD_SMP_DIRECTORY_INTEGRATION_ENABLED)));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel (sDirectoryName + " hostname")
                                                 .setCtrl (new HCEdit (new RequestField (FIELD_SMP_DIRECTORY_HOSTNAME,
                                                                                         aObject.getDirectoryHostName ())))
                                                 .setHelpText ("The " +
                                                               sDirectoryName +
                                                               " host where the business cards should be published to. This URL is only used if the " +
                                                               sDirectoryName +
                                                               " integration (see above) is enabled.")
                                                 .setErrorList (aFormErrors.getListOfField (FIELD_SMP_DIRECTORY_HOSTNAME)));

    aForm.addChild (getUIHandler ().createDataGroupHeader ("User Interface"));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("Show extended help texts by default?")
                                                 .setCtrl (new HCCheckBox (new RequestFieldBoolean (FIELD_UI_EXTENDED_HELP_ENABLED,
                                                                                                    aObject.isExtendedHelpEnabled ())))
                                                 .setHelpText ("If this checkbox is checked, the explanations of the pages and their background processes are shown expanded by default. " +
                                                               "Otherwise they are only shown on demand. " +
                                                               "Each user may change this for the current session with the 'Extended help' button at the top.")
                                                 .setErrorList (aFormErrors.getListOfField (FIELD_UI_EXTENDED_HELP_ENABLED)));
  }
}
