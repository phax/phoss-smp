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
import java.util.function.Predicate;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.Nonempty;
import com.helger.base.string.StringHelper;
import com.helger.html.hc.IHCNode;
import com.helger.html.hc.impl.HCNodeList;
import com.helger.peppol.sml.ISMLInfo;
import com.helger.peppol.smlclient.ManageServiceMetadataServiceCaller;
import com.helger.phoss.smp.config.SMPServerConfiguration;
import com.helger.phoss.smp.domain.SMPMetaManager;
import com.helger.phoss.smp.smlhook.SmpSmlHelper;
import com.helger.phoss.smp.smlsync.SMLFirstPage;
import com.helger.phoss.smp.ui.SMPCommonUI;
import com.helger.phoss.smp.ui.secure.hc.HCSMLSelect;
import com.helger.photon.audit.AuditHelper;
import com.helger.photon.bootstrap5.buttongroup.BootstrapButtonToolbar;
import com.helger.photon.bootstrap5.form.BootstrapForm;
import com.helger.photon.bootstrap5.form.BootstrapFormGroup;
import com.helger.photon.bootstrap5.pages.BootstrapWebPageUIHandler;
import com.helger.photon.core.form.FormErrorList;
import com.helger.photon.core.form.RequestField;
import com.helger.photon.uicore.css.CPageParam;
import com.helger.photon.uicore.page.WebPageExecutionContext;

public class PageSecureSMLRegDelete extends AbstractPageSecureSMLReg
{
  private static final Logger LOGGER = LoggerFactory.getLogger (PageSecureSMLRegDelete.class);

  private static final String FIELD_SML_ID = "sml";

  public PageSecureSMLRegDelete (@NonNull @Nonempty final String sID)
  {
    super (sID, "Unregister from SML");
  }

  private void _deleteSMPfromSML (@NonNull final WebPageExecutionContext aWPEC,
                                  @NonNull final FormErrorList aFormErrors)
  {
    final HCNodeList aNodeList = aWPEC.getNodeList ();
    final String sSMLID = aWPEC.params ().getAsStringTrimmed (FIELD_SML_ID);
    final ISMLInfo aSMLInfo = SMPMetaManager.getSMLInfoMgr ().getSMLInfoOfID (sSMLID);

    if (aSMLInfo == null)
      aFormErrors.addFieldError (FIELD_SML_ID, "A valid SML must be selected!");

    if (aFormErrors.isEmpty ())
    {
      final String sSMPID = SMPServerConfiguration.getSMLSMPID ();
      try
      {
        final ManageServiceMetadataServiceCaller aCaller = SmpSmlHelper.createSMLCallerSMP (aSMLInfo);
        aCaller.delete (sSMPID);

        final String sMsg = "Successfully deleted SMP '" +
                            sSMPID +
                            "' from the SML '" +
                            aSMLInfo.getManagementServiceURL () +
                            "'.";
        LOGGER.info (sMsg);
        aNodeList.addChild (success (sMsg));
        AuditHelper.onAuditExecuteSuccess ("smp-sml-delete", sSMPID, aSMLInfo.getManagementServiceURL ());
      }
      catch (final Exception ex)
      {
        final String sMsg = "Error deleting SMP '" +
                            sSMPID +
                            "' from the SML '" +
                            aSMLInfo.getManagementServiceURL () +
                            "'.";
        aNodeList.addChild (error (sMsg).addChild (SMPCommonUI.getTechnicalDetailsUI (ex)));
        AuditHelper.onAuditExecuteFailure ("smp-sml-delete",
                                           sSMPID,
                                           aSMLInfo.getManagementServiceURL (),
                                           ex.getClass (),
                                           ex.getMessage ());
      }
    }
    else
      aNodeList.addChild (BootstrapWebPageUIHandler.INSTANCE.createIncorrectInputBox (aWPEC));
  }

  /**
   * Determine how many participants would be deleted by unregistering this SMP, by reading only the
   * first page of the SML participant list. That is a constant time operation, so it can run while
   * the page is rendered.<br>
   * A failure to reach the SML deliberately does not block the deletion - this is a safety net, not
   * a gate.
   *
   * @param aSMLInfo
   *        The SML that would be used. May be <code>null</code> if none is selected.
   * @param sSMPID
   *        The configured SMP ID. May be <code>null</code> or empty if none is configured.
   * @return The node to be shown, or <code>null</code> if nothing can be said.
   */
  @Nullable
  private IHCNode _createParticipantWarning (@Nullable final ISMLInfo aSMLInfo, @Nullable final String sSMPID)
  {
    if (aSMLInfo == null || StringHelper.isEmpty (sSMPID))
      return null;

    // The count is only determined for the SML of the SMP Settings, not for the SML selected in the
    // form
    final String sSMLNote = "This refers to the SML '" +
                            aSMLInfo.getDisplayName () +
                            "' selected in the SMP Settings. If you select a different SML below, this information does not apply.";

    final SMLFirstPage aFirstPage = SMLFirstPage.read (aSMLInfo, sSMPID);
    if (aFirstPage.hasError ())
    {
      return warn (div ("The number of affected participants could not be determined, because the SML could not be queried: " +
                        aFirstPage.getErrorMessage ())).addChild (div ("Unregistering is still possible - please make sure yourself that no participant is left."))
                                                .addChild (div (sSMLNote));
    }

    final int nCount = aFirstPage.getParticipantCount ();
    if (nCount == 0)
      return success (div ("The SML currently has no participant registered for this SMP, so unregistering deletes nothing.")).addChild (div (sSMLNote));

    final String sCount = aFirstPage.hasMorePages () ? "at least " + nCount : Integer.toString (nCount);
    return error (div ("Unregistering this SMP deletes " + sCount + " participant(s) at the SML.")).addChild (div (sSMLNote))
                                                                                                    .addChild (div (
                                                                                                                   "Every deleted participant becomes free for another SMP to claim, so re-creating them later may fail. Create a reconciliation report first - its ").addChild (code ("all-in-sml.txt"))
                                                                                                                                                                                                                                                                      .addChild (" is the list you need to restore them."));
  }

  @Override
  protected void fillContent (@NonNull final WebPageExecutionContext aWPEC)
  {
    if (!canShowPage (aWPEC))
      return;

    final HCNodeList aNodeList = aWPEC.getNodeList ();
    final Locale aDisplayLocale = aWPEC.getDisplayLocale ();
    final FormErrorList aFormErrors = new FormErrorList ();
    final boolean bShowInput = true;
    final ISMLInfo aDefaultSML = SMPMetaManager.getSettings ().getSMLInfo ();
    final String sSMPID = SMPServerConfiguration.getSMLSMPID ();

    if (SMPServerConfiguration.isHREdeliveryExtensionMode ())
    {
      aNodeList.addChild (warn (HR_EXT_WARNING));
    }

    if (aWPEC.hasAction (CPageParam.ACTION_PERFORM))
    {
      _deleteSMPfromSML (aWPEC, aFormErrors);
    }

    if (bShowInput)
    {
      final Predicate <ISMLInfo> aSMLFilter = null;

      // Delete SMP from SML
      final BootstrapForm aForm = getUIHandler ().createFormSelf (aWPEC);
      aForm.addChild (info ("Delete this SMP from the SML."));
      aForm.addChild (error ("This will remove ALL participants / Service Groups from the network! Your local Service Groups will become unreachable."));
      aForm.addChild (_createParticipantWarning (aDefaultSML, sSMPID));
      aForm.addFormGroup (new BootstrapFormGroup ().setLabelMandatory ("SML")
                                                   .setCtrl (new HCSMLSelect (new RequestField (FIELD_SML_ID,
                                                                                                aDefaultSML == null ? null
                                                                                                                    : aDefaultSML.getID ()),
                                                                              aDisplayLocale,
                                                                              aSMLFilter))
                                                   .setErrorList (aFormErrors.getListOfField (FIELD_SML_ID)));
      aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("SMP ID")
                                                   .setCtrl (div (em (sSMPID)))
                                                   .setHelpText (HELPTEXT_SMP_ID));

      final BootstrapButtonToolbar aToolbar = aForm.addAndReturnChild (new BootstrapButtonToolbar (aWPEC));
      aToolbar.addHiddenField (CPageParam.PARAM_ACTION, CPageParam.ACTION_PERFORM);
      aToolbar.addSubmitButton ("Delete SMP from SML");

      aNodeList.addChild (aForm);
    }
  }
}
