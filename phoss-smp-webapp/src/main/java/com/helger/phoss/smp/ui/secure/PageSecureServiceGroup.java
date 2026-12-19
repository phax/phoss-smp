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

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.Locale;

import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.Nonempty;
import com.helger.annotation.misc.WorkInProgress;
import com.helger.base.id.factory.GlobalIDFactory;
import com.helger.base.state.EValidity;
import com.helger.base.state.IValidityIndicator;
import com.helger.base.string.StringHelper;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.collection.commons.ICommonsMap;
import com.helger.datetime.format.PDTToString;
import com.helger.html.hc.IHCNode;
import com.helger.html.hc.html.HC_Target;
import com.helger.html.hc.html.forms.HCCheckBox;
import com.helger.html.hc.html.forms.HCEdit;
import com.helger.html.hc.html.forms.HCTextArea;
import com.helger.html.hc.html.grouping.HCLI;
import com.helger.html.hc.html.grouping.HCUL;
import com.helger.html.hc.html.tabular.HCCol;
import com.helger.html.hc.html.tabular.HCRow;
import com.helger.html.hc.html.tabular.HCTable;
import com.helger.html.hc.html.textlevel.HCA;
import com.helger.html.hc.html.textlevel.HCEM;
import com.helger.html.hc.impl.HCNodeList;
import com.helger.html.hc.impl.HCTextNode;
import com.helger.html.jquery.JQuery;
import com.helger.html.jquery.JQueryAjaxBuilder;
import com.helger.html.jscode.JSAnonymousFunction;
import com.helger.html.jscode.JSAssocArray;
import com.helger.html.jscode.JSPackage;
import com.helger.html.jscode.JSParam;
import com.helger.network.port.NetworkOnlineStatusDeterminator;
import com.helger.peppol.ui.nicename.NiceNameUI;
import com.helger.peppolid.IDocumentTypeIdentifier;
import com.helger.peppolid.IParticipantIdentifier;
import com.helger.peppolid.factory.IIdentifierFactory;
import com.helger.phoss.smp.app.CSMP;
import com.helger.phoss.smp.app.SMPInternalErrorHandler;
import com.helger.phoss.smp.app.SMPWebAppConfiguration;
import com.helger.phoss.smp.dnscheck.DNSCheckCache;
import com.helger.phoss.smp.dnscheck.DNSCheckEntry;
import com.helger.phoss.smp.dnscheck.DNSCheckJob;
import com.helger.phoss.smp.dnscheck.DNSCheckResult;
import com.helger.phoss.smp.dnscheck.DNSChecker;
import com.helger.phoss.smp.domain.SMPMetaManager;
import com.helger.phoss.smp.domain.businesscard.ISMPBusinessCard;
import com.helger.phoss.smp.domain.businesscard.ISMPBusinessCardManager;
import com.helger.phoss.smp.domain.businesscard.SMPBusinessCardEntity;
import com.helger.phoss.smp.domain.redirect.ISMPRedirect;
import com.helger.phoss.smp.domain.redirect.ISMPRedirectManager;
import com.helger.phoss.smp.domain.servicegroup.ESMPServiceGroupColumn;
import com.helger.phoss.smp.domain.servicegroup.ISMPServiceGroup;
import com.helger.phoss.smp.domain.servicegroup.ISMPServiceGroupManager;
import com.helger.phoss.smp.domain.servicegroup.SMPServiceGroup;
import com.helger.phoss.smp.domain.serviceinfo.ISMPEndpoint;
import com.helger.phoss.smp.domain.serviceinfo.ISMPProcess;
import com.helger.phoss.smp.domain.serviceinfo.ISMPServiceInformation;
import com.helger.phoss.smp.domain.serviceinfo.ISMPServiceInformationManager;
import com.helger.phoss.smp.domain.serviceinfo.SMPEndpointHelper;
import com.helger.phoss.smp.domain.sgprops.ESGCustomPropertyType;
import com.helger.phoss.smp.domain.sgprops.ESGPredefinedCustomProperty;
import com.helger.phoss.smp.domain.sgprops.SGCustomProperty;
import com.helger.phoss.smp.domain.sgprops.SGCustomPropertyList;
import com.helger.phoss.smp.exception.SMPServerException;
import com.helger.phoss.smp.nicename.SMPNiceNameUI;
import com.helger.phoss.smp.rest.SMPRestDataProvider;
import com.helger.phoss.smp.settings.ISMPSettings;
import com.helger.phoss.smp.smlhook.IRegistrationHook;
import com.helger.phoss.smp.smlhook.RegistrationHookException;
import com.helger.phoss.smp.smlhook.RegistrationHookFactory;
import com.helger.phoss.smp.ui.AbstractSMPWebPageForm;
import com.helger.phoss.smp.ui.SMPCommonUI;
import com.helger.phoss.smp.ui.SMPExtensionUI;
import com.helger.phoss.smp.ui.ajax.CAjax;
import com.helger.phoss.smp.ui.cache.SMPOwnerNameCache;
import com.helger.phoss.smp.ui.cache.SMPTransportProfileCache;
import com.helger.phoss.smp.ui.secure.hc.HCSMPCustomPropertyTypeSelect;
import com.helger.phoss.smp.ui.secure.hc.HCUserSelect;
import com.helger.photon.ajax.decl.IAjaxFunctionDeclaration;
import com.helger.photon.app.PhotonUnifiedResponse;
import com.helger.photon.bootstrap5.CBootstrapCSS;
import com.helger.photon.bootstrap5.alert.BootstrapQuestionBox;
import com.helger.photon.bootstrap5.badge.BootstrapBadge;
import com.helger.photon.bootstrap5.badge.EBootstrapBadgeType;
import com.helger.photon.bootstrap5.button.BootstrapButton;
import com.helger.photon.bootstrap5.button.EBootstrapButtonSize;
import com.helger.photon.bootstrap5.button.EBootstrapButtonType;
import com.helger.photon.bootstrap5.buttongroup.BootstrapButtonToolbar;
import com.helger.photon.bootstrap5.form.BootstrapForm;
import com.helger.photon.bootstrap5.form.BootstrapFormGroup;
import com.helger.photon.bootstrap5.form.BootstrapFormHelper;
import com.helger.photon.bootstrap5.form.BootstrapViewForm;
import com.helger.photon.bootstrap5.grid.BootstrapRow;
import com.helger.photon.bootstrap5.pages.BootstrapPagesMenuConfigurator;
import com.helger.photon.bootstrap5.pages.handler.AbstractBootstrapWebPageActionHandler;
import com.helger.photon.bootstrap5.pages.handler.AbstractBootstrapWebPageActionHandlerDelete;
import com.helger.photon.bootstrap5.table.BootstrapTable;
import com.helger.photon.bootstrap5.uictrls.datatables.BootstrapDTColAction;
import com.helger.photon.bootstrap5.uictrls.datatables.BootstrapDataTables;
import com.helger.photon.core.EPhotonCoreText;
import com.helger.photon.core.execcontext.ILayoutExecutionContext;
import com.helger.photon.core.execcontext.LayoutExecutionContext;
import com.helger.photon.core.form.FormErrorList;
import com.helger.photon.core.form.RequestField;
import com.helger.photon.core.form.RequestFieldBoolean;
import com.helger.photon.icon.fontawesome6.EFontAwesome6Icon;
import com.helger.photon.io.PhotonWorkerPool;
import com.helger.photon.security.login.LoggedInUserManager;
import com.helger.photon.security.mgr.PhotonSecurityManager;
import com.helger.photon.security.user.IUser;
import com.helger.photon.security.user.IUserManager;
import com.helger.photon.uicore.css.CPageParam;
import com.helger.photon.uicore.icon.EDefaultIcon;
import com.helger.photon.uicore.js.JSJQueryHelper;
import com.helger.photon.uicore.page.EShowList;
import com.helger.photon.uicore.page.EWebPageFormAction;
import com.helger.photon.uicore.page.WebPageExecutionContext;
import com.helger.photon.uictrls.datatables.DataTables;
import com.helger.photon.uictrls.datatables.ajax.DataTablesOnDemandHelper;
import com.helger.photon.uictrls.datatables.ajax.DataTablesOnDemandRequest;
import com.helger.photon.uictrls.datatables.ajax.DataTablesOnDemandResult;
import com.helger.photon.uictrls.datatables.column.DTCol;
import com.helger.photon.uictrls.datatables.column.EDTColType;
import com.helger.servlet.request.IRequestParamMap;
import com.helger.servlet.request.RequestParamMap;
import com.helger.smpclient.extension.SMPExtensionList;
import com.helger.smpclient.url.ISMPURLProvider;
import com.helger.smpclient.url.dns.IBDXLURLProvider;
import com.helger.typeconvert.collection.StringMap;
import com.helger.url.ISimpleURL;
import com.helger.url.SimpleURL;
import com.helger.web.scope.IRequestWebScopeWithoutResponse;
import com.helger.xml.microdom.IMicroDocument;
import com.helger.xml.microdom.serialize.MicroReader;

import jakarta.annotation.Nullable;

@WorkInProgress
public final class PageSecureServiceGroup extends AbstractSMPWebPageForm <ISMPServiceGroup>
{
  final class ActionCheckDNS extends AbstractBootstrapWebPageActionHandler <ISMPServiceGroup, WebPageExecutionContext>
  {
    private ActionCheckDNS ()
    {
      super (false);
    }

    /**
     * Start the DNS check as a background job. Above a configurable number of Service Groups this
     * is the only sensible way to perform it - one NAPTR lookup per participant while a page is
     * rendered does not scale.
     */
    private void _startBackgroundCheck (@NonNull final WebPageExecutionContext aWPEC)
    {
      if (!DNSCheckCache.LOCK.tryAcquire (aWPEC.getLoggedInUserID ()))
      {
        aWPEC.postRedirectGetInternal (warn ("A DNS check is already running in the background. Please wait until it is finished."));
      }
      else
      {
        try
        {
          PhotonWorkerPool.getInstance ().run (DNSCheckJob.JOB_TYPE, new DNSCheckJob (aWPEC.getLoggedInUserID ()));
        }
        catch (final RuntimeException ex)
        {
          // The job was never started, so it can never release the lock
          DNSCheckCache.LOCK.release ();
          throw ex;
        }
        aWPEC.postRedirectGetInternal (success ("The DNS check is now running in the background. Refresh this page to see the result."),
                                       new StringMap ().add (CPageParam.PARAM_ACTION, ACTION_CHECK_DNS));
      }
    }

    @NonNull
    public EShowList handleAction (@NonNull final WebPageExecutionContext aWPEC,
                                   @Nullable final ISMPServiceGroup aSelectedObject)
    {
      final Locale aDisplayLocale = aWPEC.getDisplayLocale ();
      final HCNodeList aNodeList = aWPEC.getNodeList ();
      final ISMPServiceGroupManager aServiceGroupMgr = SMPMetaManager.getServiceGroupMgr ();
      final ISMPSettings aSettings = SMPMetaManager.getSettings ();

      if (aWPEC.hasSubAction (ACTION_START_DNS_CHECK))
      {
        _startBackgroundCheck (aWPEC);
        // Never reached - the action performs a redirect
      }

      aNodeList.addChild (getUIHandler ().createActionHeader ("Check DNS state of participants"));

      // If your local Linux client does not allow you to
      // query e.g. NAPTR records
      aNodeList.addChild (warn ("The information on this page may be totally unreliable, depending on your OS DNS client. This is just an indicator - sorry."));

      // Simple check if we're online or not
      boolean bOffline = NetworkOnlineStatusDeterminator.getNetworkStatus ().isOffline ();
      if (bOffline && SecureSessionState.getInstance ().isAnyHttpProxyEnabled ())
      {
        // TODO this is a work around because the network
        // status determination fails with a proxy enabled
        bOffline = false;
      }
      if (bOffline)
      {
        aNodeList.addChild (warn ("It seems like you are offline! So please interpret the results on this page with care!"));
      }
      else
      {
        // In case you made a test and want to see the
        // results immediately reflected
        aNodeList.addChild (info ("Please note that some DNS changes need some time to propagate! All changes should usually be visible within 1 hour!"));
      }

      final ISMPURLProvider aURLProvider = SMPMetaManager.getSMPURLProvider ();
      if (!(aURLProvider instanceof final IBDXLURLProvider aRealProvider))
      {
        // Of course this should never happen
        LOGGER.error ("Unexpected URL provider found: " + aURLProvider);
        aNodeList.addChild (error ("The configured URL provider cannot resolve participants via DNS."));
        return EShowList.DONT_SHOW_LIST;
      }

      final ICommonsList <IParticipantIdentifier> aAllParticipantIDs = new CommonsArrayList <> ();
      for (final ISMPServiceGroup aServiceGroup : aServiceGroupMgr.getAllSMPServiceGroups ())
        aAllParticipantIDs.add (aServiceGroup.getParticipantIdentifier ());

      final boolean bAsync = DNSChecker.isAsyncNeeded (aAllParticipantIDs);
      final boolean bCheckRunning = DNSCheckCache.LOCK.isRunning ();
      final DNSCheckResult aResult;
      if (bAsync)
      {
        // Too many participants to check them while this page is rendered
        aNodeList.addChild (info ("This SMP holds " +
                                  aAllParticipantIDs.size () +
                                  " Service Group(s), so the DNS check runs in the background and this page shows the result of the last run."));
        if (bCheckRunning)
        {
          final LocalDateTime aStartDT = DNSCheckCache.LOCK.getStartDateTime ();
          aNodeList.addChild (warn ("A DNS check is currently running in the background" +
                                    (aStartDT == null ? ""
                                                      : " (started at " +
                                                        PDTToString.getAsString (aStartDT, aDisplayLocale) +
                                                        ")") +
                                    "."));
        }
        aResult = DNSCheckCache.getResult ();
      }
      else
      {
        // Few enough participants to check them right away
        aResult = DNSChecker.checkAll (aRealProvider, aAllParticipantIDs, aSettings.getSMLDNSZone ());
      }

      {
        final BootstrapButtonToolbar aToolbar = new BootstrapButtonToolbar (aWPEC);
        aToolbar.addButton ("Refresh",
                            aWPEC.getSelfHref ().add (CPageParam.PARAM_ACTION, ACTION_CHECK_DNS),
                            EDefaultIcon.REFRESH);
        if (bAsync)
        {
          aToolbar.addChild (new BootstrapButton ().addChild ("Check now in the background")
                                                   .setIcon (EDefaultIcon.NEXT)
                                                   .setOnClick (aWPEC.getSelfHref ()
                                                                     .add (CPageParam.PARAM_ACTION, ACTION_CHECK_DNS)
                                                                     .add (CPageParam.PARAM_SUBACTION,
                                                                           ACTION_START_DNS_CHECK))
                                                   .setDisabled (bCheckRunning || bOffline));
        }
        aNodeList.addChild (aToolbar);
      }

      if (aResult == null)
      {
        aNodeList.addChild (warn ("No DNS check was performed yet. Please start one."));
      }
      else
      {
        aNodeList.addChild (info ("The result below was determined at " +
                                  PDTToString.getAsString (aResult.getStartDateTime (), aDisplayLocale) +
                                  " and took " +
                                  aResult.getDuration ().toMillis () +
                                  " ms for " +
                                  aResult.getEntryCount () +
                                  " participant(s)."));

        final HCTable aTable = new HCTable (new DTCol ("Service group"),
                                            new DTCol ("DNS name (not clickable)").setWidth ("50%"),
                                            new DTCol ("SMP URI").setDataSort (2, 0),
                                            new DTCol ("Action")).setID (getID () + "_checkdns");
        for (final DNSCheckEntry aEntry : aResult.getAllEntries ())
        {
          final IParticipantIdentifier aParticipantID = aEntry.getParticipantIdentifier ();
          final String sServiceGroupID = SMPServiceGroup.createSMPServiceGroupID (aParticipantID);

          final HCRow aRow = aTable.addBodyRow ();
          aRow.addCell (aParticipantID.getURIEncoded ());
          // This host name cannot be opened in the browser, so no link
          aRow.addCell (aEntry.getDNSName () != null ? new HCTextNode (aEntry.getDNSName ())
                                                     : new HCEM ().addChild ("DNS resolve failed"));

          switch (aEntry.getState ())
          {
            case RESOLVED ->
            {
              final String sURI = aEntry.getSMPURI ();
              aRow.addCell (new HCA (new SimpleURL (sURI)).setTargetBlank ().addChild (sURI));
              aRow.addCell (new BootstrapButton (EBootstrapButtonType.DANGER, EBootstrapButtonSize.SMALL).addChild (
                                                                                                                    "Unregister from SML")
                                                                                                         .setOnClick (aWPEC.getSelfHref ()
                                                                                                                           .add (CPageParam.PARAM_ACTION,
                                                                                                                                 ACTION_UNREGISTER_FROM_SML)
                                                                                                                           .add (CPageParam.PARAM_OBJECT,
                                                                                                                                 sServiceGroupID))
                                                                                                         .setDisabled (bOffline ||
                                                                                                                       !aSettings.isSMLEnabled ()));
            }
            case NOT_REGISTERED ->
            {
              aRow.addCell (new BootstrapBadge (EBootstrapBadgeType.DANGER).addChild ("is not registered in SML"));
              aRow.addCell (new BootstrapButton (EBootstrapButtonSize.SMALL).addChild ("Register in SML")
                                                                            .setOnClick (aWPEC.getSelfHref ()
                                                                                              .add (CPageParam.PARAM_ACTION,
                                                                                                    ACTION_REGISTER_TO_SML)
                                                                                              .add (CPageParam.PARAM_OBJECT,
                                                                                                    sServiceGroupID))
                                                                            .setDisabled (bOffline ||
                                                                                          !aSettings.isSMLEnabled ()));
            }
            default ->
            {
              // Every row must have one cell per column - DataTables counts cells and does not
              // support colspan in a body row
              aRow.addCell (new BootstrapBadge (EBootstrapBadgeType.WARNING).addChild ("Lookup failed" +
                                                                                       (aEntry.getErrorMessage () == null ? ""
                                                                                                                          : ": " +
                                                                                                                            aEntry.getErrorMessage ())));
              aRow.addCell ();
            }
          }
        }

        final DataTables aDataTables = BootstrapDataTables.createDefaultDataTables (aWPEC, aTable);
        aNodeList.addChild (aTable).addChild (aDataTables);
      }

      {
        final BootstrapButtonToolbar aToolbar = new BootstrapButtonToolbar (aWPEC);
        aToolbar.addButtonBack (aDisplayLocale);
        aNodeList.addChild (aToolbar);
      }

      return EShowList.DONT_SHOW_LIST;
    }
  }

  private static final Logger LOGGER = LoggerFactory.getLogger (PageSecureServiceGroup.class);

  private static final String FIELD_PARTICIPANT_ID_SCHEME = "participantidscheme";
  private static final String FIELD_PARTICIPANT_ID_VALUE = "participantidvalue";
  private static final String FIELD_OWNING_USER_ID = "owninguser";
  private static final String FIELD_EXTENSION = "extension";
  private static final String PREFIX_CUSTPROP = "custprop";
  private static final String SUFFIX_TYPE = "type";
  private static final String SUFFIX_NAME = "name";
  private static final String SUFFIX_VALUE = "value";
  private static final String TMP_ID_PREFIX = "tmp";

  private static final String ACTION_CHECK_DNS = "checkdns";
  private static final String ACTION_START_DNS_CHECK = "startdnscheck";
  private static final String ACTION_REGISTER_TO_SML = "register-to-sml";
  private static final String ACTION_UNREGISTER_FROM_SML = "unregister-from-sml";

  private static final String PARAM_CREATE_IN_SML = "create-in-sml";
  private static final String PARAM_DELETE_IN_SML = "delete-in-sml";

  private static final IAjaxFunctionDeclaration AJAX_CREATE_CUSTPROP;

  static
  {
    AJAX_CREATE_CUSTPROP = CAjax.addAjaxWithLogin ((aRequestScope, aAjaxResponse) -> {
      final LayoutExecutionContext aLEC = LayoutExecutionContext.createForAjaxOrAction (aRequestScope);
      final IHCNode aNode = _createCustomPropertyInputForm (aLEC,
                                                            (SGCustomProperty) null,
                                                            (String) null,
                                                            new FormErrorList ());

      // Build the HTML response
      aAjaxResponse.html (aNode);
    });
  }

  private final IAjaxFunctionDeclaration m_aAjaxOnDemand = DataTablesOnDemandHelper.registerAjaxFunction (this::_getOnDemandData,
                                                                                                          CAjax.FILTER_IS_USER_LOGGED_IN);

  public PageSecureServiceGroup (@NonNull @Nonempty final String sID)
  {
    super (sID, "Service Groups");
    setDeleteHandler (new AbstractBootstrapWebPageActionHandlerDelete <ISMPServiceGroup, WebPageExecutionContext> ()
    {
      @Override
      protected void showQuery (@NonNull final WebPageExecutionContext aWPEC,
                                @NonNull final BootstrapForm aForm,
                                @Nullable final ISMPServiceGroup aSelectedObject)
      {
        final ISMPSettings aSettings = SMPMetaManager.getSettings ();
        aForm.setLeft (0);

        final BootstrapQuestionBox aQB = question (div ("Are you sure you want to delete the complete SMP Service Group '" +
                                                        aSelectedObject.getParticipantIdentifier ().getURIEncoded () +
                                                        "'?")).addChild (div ("This means that all Endpoints and all Redirects are deleted as well."));
        if (SMPMetaManager.hasBusinessCardMgr ())
          aQB.addChild (div ("If a Business Card for this Service Group exists, it will also be deleted."));
        if (aSettings.isSMLEnabled ())
          aQB.addChild (div ("Since the connection to the SML is active this Service Group will also be deleted from the SML!"));

        aForm.addChild (aQB);

        aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("Delete in SML?")
                                                     .setCtrl (new HCCheckBox (new RequestFieldBoolean (PARAM_DELETE_IN_SML,
                                                                                                        aSettings.isSMLEnabled ())))
                                                     .setHelpText ("Handle with care. If this checkbox is not checked but the Service Group was created in the SML, you create a dead record!"));
      }

      @Override
      protected void performAction (@NonNull final WebPageExecutionContext aWPEC,
                                    @Nullable final ISMPServiceGroup aSelectedObject)
      {
        final HCNodeList aNL = new HCNodeList ();
        final ISMPSettings aSettings = SMPMetaManager.getSettings ();
        final IParticipantIdentifier aParticipantID = aSelectedObject.getParticipantIdentifier ();

        try
        {
          final boolean bDeleteInSML = aWPEC.params ()
                                            .isCheckBoxChecked (PARAM_DELETE_IN_SML, aSettings.isSMLEnabled ());

          // Delete the service group both locally and on the SML (if active)!
          final ISMPServiceGroupManager aServiceGroupMgr = SMPMetaManager.getServiceGroupMgr ();
          if (aServiceGroupMgr.deleteSMPServiceGroup (aParticipantID, bDeleteInSML).isChanged ())
          {
            aNL.addChild (success ("The SMP Service Group for participant '" +
                                   aParticipantID.getURIEncoded () +
                                   "' was successfully deleted!"));
          }
          else
          {
            aNL.addChild (error ("The SMP Service Group for participant '" +
                                 aParticipantID.getURIEncoded () +
                                 "' could not be deleted! Please check the logs."));
          }
        }
        catch (final Exception ex)
        {
          aNL.addChild (error ("Error deleting the SMP Service Group for participant '" +
                               aParticipantID.getURIEncoded () +
                               "'.").addChild (SMPCommonUI.getTechnicalDetailsUI (ex)));
        }
        aWPEC.postRedirectGetInternal (aNL);
      }
    });
    addCustomHandler (ACTION_CHECK_DNS, new ActionCheckDNS ());
    addCustomHandler (ACTION_REGISTER_TO_SML,
                      new AbstractBootstrapWebPageActionHandler <ISMPServiceGroup, WebPageExecutionContext> (true)
                      {
                        @NonNull
                        public EShowList handleAction (@NonNull final WebPageExecutionContext aWPEC,
                                                       @NonNull final ISMPServiceGroup aSelectedObject)
                        {
                          final StringMap aTargetParams = new StringMap ();
                          aTargetParams.putIn (CPageParam.PARAM_ACTION, ACTION_CHECK_DNS);
                          final IRegistrationHook aHook = RegistrationHookFactory.getInstance ();
                          final IParticipantIdentifier aParticipantID = aSelectedObject.getParticipantIdentifier ();
                          try
                          {
                            aHook.createServiceGroup (aParticipantID);
                            aWPEC.postRedirectGetInternal (success ("The Service Group '" +
                                                                    aParticipantID.getURIEncoded () +
                                                                    "' was successfully registered at the configured SML!"),
                                                           aTargetParams);
                          }
                          catch (final RegistrationHookException ex)
                          {
                            aWPEC.postRedirectGetInternal (error ("Error registering the Service Group '" +
                                                                  aParticipantID.getURIEncoded () +
                                                                  "' at the configured SML!").addChild (SMPCommonUI.getTechnicalDetailsUI (ex)),
                                                           aTargetParams);
                          }
                          // Never reached
                          return EShowList.DONT_SHOW_LIST;
                        }
                      });
    addCustomHandler (ACTION_UNREGISTER_FROM_SML,
                      new AbstractBootstrapWebPageActionHandler <ISMPServiceGroup, WebPageExecutionContext> (true)
                      {
                        @NonNull
                        public EShowList handleAction (@NonNull final WebPageExecutionContext aWPEC,
                                                       @NonNull final ISMPServiceGroup aSelectedObject)
                        {
                          final StringMap aTargetParams = new StringMap ();
                          aTargetParams.putIn (CPageParam.PARAM_ACTION, ACTION_CHECK_DNS);
                          final IRegistrationHook aHook = RegistrationHookFactory.getInstance ();
                          try
                          {
                            aHook.deleteServiceGroup (aSelectedObject.getParticipantIdentifier ());
                            aWPEC.postRedirectGetInternal (success ("The Service Group '" +
                                                                    aSelectedObject.getParticipantIdentifier ()
                                                                                   .getURIEncoded () +
                                                                    "' was successfully unregistered from the configured SML!"),
                                                           aTargetParams);
                          }
                          catch (final RegistrationHookException ex)
                          {
                            aWPEC.postRedirectGetInternal (error ("Error unregistering the Service Group '" +
                                                                  aSelectedObject.getParticipantIdentifier ()
                                                                                 .getURIEncoded () +
                                                                  "' from the configured SML!").addChild (SMPCommonUI.getTechnicalDetailsUI (ex)),
                                                           aTargetParams);
                          }
                          // Never reached
                          return EShowList.DONT_SHOW_LIST;
                        }
                      });
  }

  @Override
  @NonNull
  protected IValidityIndicator isValidToDisplayPage (@NonNull final WebPageExecutionContext aWPEC)
  {
    final HCNodeList aNodeList = aWPEC.getNodeList ();
    final IUserManager aUserMgr = PhotonSecurityManager.getUserMgr ();
    if (aUserMgr.getActiveUserCount () == 0)
    {
      aNodeList.addChild (warn ("No user is present! At least one user must be present to create a service group."));
      aNodeList.addChild (new BootstrapButton ().addChild ("Create new user")
                                                .setOnClick (createCreateURL (aWPEC,
                                                                              BootstrapPagesMenuConfigurator.MENU_ADMIN_SECURITY_USER))
                                                .setIcon (EDefaultIcon.YES));
      return EValidity.INVALID;
    }
    return super.isValidToDisplayPage (aWPEC);
  }

  @Override
  @Nullable
  protected ISMPServiceGroup getSelectedObject (@NonNull final WebPageExecutionContext aWPEC,
                                                @Nullable final String sID)
  {
    if (sID == null)
      return null;

    final ISMPServiceGroupManager aServiceGroupMgr = SMPMetaManager.getServiceGroupMgr ();
    final IIdentifierFactory aIdentifierFactory = SMPMetaManager.getIdentifierFactory ();
    return aServiceGroupMgr.getSMPServiceGroupOfID (aIdentifierFactory.parseParticipantIdentifier (sID));
  }

  /**
   * Create the tree of all Document Types, Processes and Endpoints of a single Service Group -
   * similar to what {@link PageSecureEndpointTree} shows for all Service Groups.
   *
   * @param aWPEC
   *        The current context. May not be <code>null</code>.
   * @param aParticipantID
   *        The Participant ID of the Service Group. May not be <code>null</code>.
   * @param aServiceInfos
   *        All Service Information objects of that Service Group. May not be <code>null</code>.
   * @return Never <code>null</code>.
   */
  @NonNull
  private IHCNode _createEndpointTree (@NonNull final WebPageExecutionContext aWPEC,
                                       @NonNull final IParticipantIdentifier aParticipantID,
                                       @NonNull final ICommonsList <ISMPServiceInformation> aServiceInfos)
  {
    final Locale aDisplayLocale = aWPEC.getDisplayLocale ();
    final SMPRestDataProvider aRDP = new SMPRestDataProvider (aWPEC.getRequestScope ());

    // Use the cache here, to avoid too many DB lookups
    final SMPTransportProfileCache aTPCache = new SMPTransportProfileCache ();

    final HCUL aULDT = new HCUL ();
    for (final ISMPServiceInformation aServiceInfo : aServiceInfos.getSortedInline (ISMPServiceInformation.comparator ()))
    {
      final IDocumentTypeIdentifier aDocTypeID = aServiceInfo.getDocumentTypeIdentifier ();

      final HCUL aULP = new HCUL ();
      final ICommonsList <ISMPProcess> aProcesses = aServiceInfo.getAllProcesses ()
                                                                .getSortedInline (ISMPProcess.comparator ());
      for (final ISMPProcess aProcess : aProcesses)
      {
        final BootstrapTable aEPTable = new BootstrapTable (HCCol.star (), HCCol.star (), HCCol.star (), HCCol.star ())
                                                                                                                       .setBordered (true);
        aEPTable.addHeaderRow ().addCells ("Transport Profile", "Validity", "Endpoint reference", "");

        final ICommonsList <ISMPEndpoint> aEndpoints = aProcess.getAllEndpoints ()
                                                               .getSortedInline (ISMPEndpoint.comparator ());
        for (final ISMPEndpoint aEndpoint : aEndpoints)
        {
          final ISimpleURL aViewURL = createViewURL (aWPEC,
                                                     CMenuSecure.MENU_ENDPOINT_LIST,
                                                     aServiceInfo.getID (),
                                                     AbstractPageSecureEndpoint.createParamMap (aServiceInfo,
                                                                                                aProcess,
                                                                                                aEndpoint));

          final HCRow aBodyRow = aEPTable.addBodyRow ();

          final String sTransportProfile = aEndpoint.getTransportProfile ();
          aBodyRow.addCell (new HCA (aViewURL).addChild (SMPNiceNameUI.getTransportProfile (sTransportProfile,
                                                                                            aTPCache.getFromCache (sTransportProfile),
                                                                                            false)));

          aBodyRow.addCell (SMPEndpointHelper.getAsValidityString (aEndpoint.getServiceActivationDate (),
                                                                   aEndpoint.getServiceExpirationDate (),
                                                                   aDisplayLocale));

          aBodyRow.addCell (aEndpoint.getEndpointReference ());

          aBodyRow.addAndReturnCell (new HCA (aViewURL).setTitle ("View Endpoint")
                                                       .addChild (EDefaultIcon.MAGNIFIER.getAsNode ()))
                  .addClass (CSS_CLASS_RIGHT);
        }

        // Show process + endpoints
        final HCLI aLIP = aULP.addItem ();
        aLIP.addChild (div (NiceNameUI.createProcessID (aDocTypeID, aProcess.getProcessIdentifier (), false)));
        if (aEndpoints.isEmpty ())
          aLIP.addChild (badgeInfo ("This Process has no assigned Endpoints"));
        else
          aLIP.addChild (aEPTable);
      }

      // Show document type + children
      final HCLI aLIDT = aULDT.addItem ();
      aLIDT.addChild (div (NiceNameUI.createDocTypeID (aDocTypeID, false)).addChild (" ")
                                                                          .addChild (new HCA (new SimpleURL (aRDP.getServiceMetadataReferenceHref (aParticipantID,
                                                                                                                                                   aDocTypeID))).setTitle ("Perform SMP query on Document Type")
                                                                                                                                                                .setTargetBlank ()
                                                                                                                                                                .addChild (EFontAwesome6Icon.UP_RIGHT_FROM_SQUARE.getAsNode ())));
      if (aProcesses.isEmpty ())
        aLIDT.addChild (badgeInfo ("This Document Type has no assigned Processes"));
      else
        aLIDT.addChild (aULP);
    }
    return aULDT;
  }

  /**
   * Create the table of all Redirects of a single Service Group.
   *
   * @param aWPEC
   *        The current context. May not be <code>null</code>.
   * @param aRedirects
   *        All Redirects of that Service Group. May not be <code>null</code>.
   * @return Never <code>null</code>.
   */
  @NonNull
  private static IHCNode _createRedirectTable (@NonNull final WebPageExecutionContext aWPEC,
                                               @NonNull final ICommonsList <ISMPRedirect> aRedirects)
  {
    final BootstrapTable aTable = new BootstrapTable (HCCol.star (), HCCol.star (), HCCol.star (), HCCol.star ())
                                                                                                                 .setBordered (true);
    aTable.addHeaderRow ().addCells ("Document Type ID", "Target URL", "Subject unique identifier", "");
    for (final ISMPRedirect aRedirect : aRedirects.getSortedInline (ISMPRedirect.comparator ()))
    {
      final ISimpleURL aViewURL = createViewURL (aWPEC,
                                                 CMenuSecure.MENU_REDIRECTS,
                                                 aRedirect.getID (),
                                                 PageSecureRedirect.createParamMap (aRedirect));

      final HCRow aBodyRow = aTable.addBodyRow ();
      aBodyRow.addCell (new HCA (aViewURL).addChild (NiceNameUI.createDocTypeID (aRedirect.getDocumentTypeIdentifier (),
                                                                                 false)));
      aBodyRow.addCell (HCA.createLinkedWebsite (aRedirect.getTargetHref (), HC_Target.BLANK));
      aBodyRow.addCell (aRedirect.getSubjectUniqueIdentifier ());
      aBodyRow.addAndReturnCell (new HCA (aViewURL).setTitle ("View Redirect")
                                                   .addChild (EDefaultIcon.MAGNIFIER.getAsNode ()))
              .addClass (CSS_CLASS_RIGHT);
    }
    return aTable;
  }

  @Override
  protected void showSelectedObject (@NonNull final WebPageExecutionContext aWPEC,
                                     @NonNull final ISMPServiceGroup aSelectedObject)
  {
    final HCNodeList aNodeList = aWPEC.getNodeList ();
    final Locale aDisplayLocale = aWPEC.getDisplayLocale ();
    final IParticipantIdentifier aParticipantID = aSelectedObject.getParticipantIdentifier ();
    final ISMPSettings aSettings = SMPMetaManager.getSettings ();
    final boolean bShowBusinessCard = CSMP.ENABLE_ISSUE_56 && aSettings.isDirectoryIntegrationEnabled ();

    EFontAwesome6Icon.registerResourcesForThisRequest ();

    aNodeList.addChild (getUIHandler ().createActionHeader ("Show details of service group '" +
                                                            aSelectedObject.getID () +
                                                            "'"));

    final BootstrapViewForm aForm = new BootstrapViewForm ();
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("Participant ID")
                                                 .setCtrl (aParticipantID.getURIEncoded ()));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("Owning user")
                                                 .setCtrl (SMPCommonUI.getOwnerName (aSelectedObject.getOwnerID ())));
    if (aSelectedObject.getExtensions ().extensions ().isNotEmpty ())
      aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("Extension")
                                                   .setCtrl (SMPExtensionUI.getExtensionDisplay (aSelectedObject)));

    // Show custom properties
    final SGCustomPropertyList aCustomProperties = aSelectedObject.getCustomProperties ();
    if (aCustomProperties != null && aCustomProperties.isNotEmpty ())
    {
      aForm.addChild (getUIHandler ().createDataGroupHeader ("Custom Properties"));

      final HCTable aCPTable = new HCTable (new DTCol ("Type"), new DTCol ("Name"), new DTCol ("Value")).setID (
                                                                                                                getID () +
                                                                                                                "_customprops");
      aCustomProperties.forEach (x -> {
        final HCRow aRow = aCPTable.addBodyRow ();
        aRow.addCell (x.getType ().getDisplayText (aDisplayLocale));

        // Check if this is a predefined property
        final ESGPredefinedCustomProperty ePredefined = ESGPredefinedCustomProperty.getFromNameOrNull (x.getName ());
        if (ePredefined != null)
          aRow.addCell (new HCNodeList ().addChild (x.getName ())
                                         .addChild (" ")
                                         .addChild (badgeSuccess (ePredefined.getDisplayText (aDisplayLocale))));
        else
          aRow.addCell (x.getName ());
        aRow.addCell (x.getValue ());
      });
      aForm.addChildren (aCPTable, BootstrapDataTables.createDefaultDataTables (aWPEC, aCPTable));
    }

    // Show all Document Types, Processes and Endpoints assigned to this Service Group
    {
      final ISMPServiceInformationManager aServiceInfoMgr = SMPMetaManager.getServiceInformationMgr ();
      final ICommonsList <ISMPServiceInformation> aServiceInfos = aServiceInfoMgr.getAllSMPServiceInformationOfServiceGroup (aParticipantID);

      int nEndpoints = 0;
      for (final ISMPServiceInformation aServiceInfo : aServiceInfos)
        nEndpoints += aServiceInfo.getTotalEndpointCount ();

      final int nDocTypes = aServiceInfos.size ();
      aForm.addChild (getUIHandler ().createDataGroupHeader ("Endpoints (" +
                                                             nDocTypes +
                                                             " Document Type" +
                                                             (nDocTypes == 1 ? "" : "s") +
                                                             ", " +
                                                             nEndpoints +
                                                             " Endpoint" +
                                                             (nEndpoints == 1 ? "" : "s") +
                                                             ")"));
      if (aServiceInfos.isEmpty ())
        aForm.addChild (badgeInfo ("This Service Group has no assigned Endpoints"));
      else
        aForm.addChild (_createEndpointTree (aWPEC, aParticipantID, aServiceInfos));
    }

    // Show all Redirects assigned to this Service Group
    {
      final ISMPRedirectManager aRedirectMgr = SMPMetaManager.getRedirectMgr ();
      final ICommonsList <ISMPRedirect> aRedirects = aRedirectMgr.getAllSMPRedirectsOfServiceGroup (aParticipantID);

      aForm.addChild (getUIHandler ().createDataGroupHeader ("Redirects (" + aRedirects.size () + ")"));
      if (aRedirects.isEmpty ())
        aForm.addChild (badgeInfo ("This Service Group has no assigned Redirects"));
      else
        aForm.addChild (_createRedirectTable (aWPEC, aRedirects));
    }

    if (bShowBusinessCard)
    {
      aForm.addChild (getUIHandler ().createDataGroupHeader ("Business Card Details"));

      final ISMPBusinessCardManager aBCMgr = SMPMetaManager.getBusinessCardMgr ();
      final ISMPBusinessCard aBC = aBCMgr.getSMPBusinessCardOfID (aParticipantID);
      if (aBC != null)
      {
        int nIndex = 0;
        for (final SMPBusinessCardEntity aEntity : aBC.getAllEntities ())
        {
          ++nIndex;
          aForm.addChild (PageSecureBusinessCard.showBusinessCardEntity (aEntity, nIndex, aDisplayLocale));
        }
      }
    }

    aNodeList.addChild (aForm);
  }

  @NonNull
  private static HCRow _createCustomPropertyInputForm (@NonNull final ILayoutExecutionContext aLEC,
                                                       @Nullable final SGCustomProperty aExistingCustProp,
                                                       @Nullable final String sExistingID,
                                                       @NonNull final FormErrorList aFormErrors)
  {
    final Locale aDisplayLocale = aLEC.getDisplayLocale ();
    final String sIdentifierID = StringHelper.isNotEmpty (sExistingID) ? sExistingID
                                                                       : TMP_ID_PREFIX +
                                                                         Integer.toString (GlobalIDFactory.getNewIntID ());

    final HCRow aRow = new HCRow ();

    // Custom Property type
    {
      final String sFieldName = RequestParamMap.getFieldName (PREFIX_CUSTPROP, sIdentifierID, SUFFIX_TYPE);
      final var aCtrl = new HCSMPCustomPropertyTypeSelect (new RequestField (sFieldName,
                                                                             aExistingCustProp == null ? ESGCustomPropertyType.DEFAULT.getID ()
                                                                                                       : aExistingCustProp.getType ()
                                                                                                                          .getID ()),
                                                           aDisplayLocale);
      aCtrl.addClass (CBootstrapCSS.FORM_CONTROL);
      aRow.addCell (aCtrl,
                    BootstrapFormHelper.createDefaultErrorNode (aFormErrors.getListOfField (sFieldName),
                                                                aDisplayLocale));
    }

    // Custom Property name
    {
      final String sFieldName = RequestParamMap.getFieldName (PREFIX_CUSTPROP, sIdentifierID, SUFFIX_NAME);
      final var aCtrl = new HCEdit (new RequestField (sFieldName,
                                                      aExistingCustProp == null ? null : aExistingCustProp.getName ()))
                                                                                                                       .setMaxLength (SGCustomProperty.NAME_MAX_LEN)
                                                                                                                       .setPlaceholder ("Custom Property name");
      aCtrl.addClass (CBootstrapCSS.FORM_CONTROL);
      aRow.addCell (aCtrl,
                    BootstrapFormHelper.createDefaultErrorNode (aFormErrors.getListOfField (sFieldName),
                                                                aDisplayLocale));
    }

    // Custom Property Value
    {
      final String sFieldValue = RequestParamMap.getFieldName (PREFIX_CUSTPROP, sIdentifierID, SUFFIX_VALUE);
      final var aCtrl = new HCEdit (new RequestField (sFieldValue,
                                                      aExistingCustProp == null ? null : aExistingCustProp.getValue ()))
                                                                                                                        .setMaxLength (SGCustomProperty.VALUE_MAX_LEN)
                                                                                                                        .setPlaceholder ("Custom Property value");
      aCtrl.addClass (CBootstrapCSS.FORM_CONTROL);
      aRow.addCell (aCtrl,
                    BootstrapFormHelper.createDefaultErrorNode (aFormErrors.getListOfField (sFieldValue),
                                                                aDisplayLocale));
    }

    aRow.addCell (new BootstrapButton (EBootstrapButtonSize.SMALL).setIcon (EDefaultIcon.DELETE)
                                                                  .setOnClick (JQuery.idRef (aRow).remove ()));

    return aRow;
  }

  @Override
  protected void showInputForm (@NonNull final WebPageExecutionContext aWPEC,
                                @Nullable final ISMPServiceGroup aSelectedObject,
                                @NonNull final BootstrapForm aForm,
                                final boolean bFormSubmitted,
                                @NonNull final EWebPageFormAction eFormAction,
                                @NonNull final FormErrorList aFormErrors)
  {
    final IRequestWebScopeWithoutResponse aRequestScope = aWPEC.getRequestScope ();
    final Locale aDisplayLocale = aWPEC.getDisplayLocale ();
    final boolean bEdit = eFormAction.isEdit ();
    final IIdentifierFactory aIdentifierFactory = SMPMetaManager.getIdentifierFactory ();
    final ISMPSettings aSettings = SMPMetaManager.getSettings ();

    aForm.addChild (getUIHandler ().createActionHeader (bEdit ? "Edit service group '" + aSelectedObject.getID () + "'"
                                                              : "Create new service group"));

    {
      final String sDefaultScheme = aIdentifierFactory.getDefaultParticipantIdentifierScheme ();
      final BootstrapRow aRow = new BootstrapRow ();
      aRow.createColumn (GS_IDENTIFIER_SCHEME)
          .addChild (new HCEdit (new RequestField (FIELD_PARTICIPANT_ID_SCHEME,
                                                   aSelectedObject != null ? aSelectedObject.getParticipantIdentifier ()
                                                                                            .getScheme ()
                                                                           : sDefaultScheme)).setPlaceholder ("Identifier scheme")
                                                                                             .setReadOnly (bEdit));
      aRow.createColumn (GS_IDENTIFIER_VALUE)
          .addChild (new HCEdit (new RequestField (FIELD_PARTICIPANT_ID_VALUE,
                                                   aSelectedObject != null ? aSelectedObject.getParticipantIdentifier ()
                                                                                            .getValue () : null))
                                                                                                                 .setPlaceholder ("Identifier value")
                                                                                                                 .setReadOnly (bEdit));

      aForm.addFormGroup (new BootstrapFormGroup ().setLabelMandatory ("Participant ID")
                                                   .setCtrl (aRow)
                                                   .setHelpText ("The participant identifier for which the service group should be created. The left part is the identifier scheme" +
                                                                 (sDefaultScheme == null ? ""
                                                                                         : " (default: " +
                                                                                           sDefaultScheme +
                                                                                           ")") +
                                                                 ", the right part is the identifier value (e.g. 9915:test)")
                                                   .setErrorList (aFormErrors.getListOfFields (FIELD_PARTICIPANT_ID_SCHEME,
                                                                                               FIELD_PARTICIPANT_ID_VALUE)));
    }

    aForm.addFormGroup (new BootstrapFormGroup ().setLabelMandatory ("Owning User")
                                                 .setCtrl (new HCUserSelect (new RequestField (FIELD_OWNING_USER_ID,
                                                                                               aSelectedObject != null ? aSelectedObject.getOwnerID ()
                                                                                                                       : LoggedInUserManager.getInstance ()
                                                                                                                                            .getCurrentUserID ()),
                                                                             aDisplayLocale))
                                                 .setHelpText ("The user who owns this entry. Only this user can make changes via the REST API.")
                                                 .setErrorList (aFormErrors.getListOfField (FIELD_OWNING_USER_ID)));

    if (!bEdit)
    {
      // Show only on creation
      aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("Create in SML?")
                                                   .setCtrl (new HCCheckBox (new RequestFieldBoolean (PARAM_CREATE_IN_SML,
                                                                                                      aSettings.isSMLEnabled ())))
                                                   .setHelpText ("Handle with care. If this checkbox is not checked, the participant is only created locally and cannot be reached from the outside."));
    }

    aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("Extension")
                                                 .setCtrl (new HCTextArea (new RequestField (FIELD_EXTENSION,
                                                                                             aSelectedObject != null ? SMPExtensionUI.getSerializedExtensionsForEdit (aSelectedObject.getExtensions ())
                                                                                                                     : null)).setRows (CSMP.TEXT_AREA_CERT_EXTENSION))
                                                 .setHelpText ("Optional extension to the service group. If present it must be valid " +
                                                               (SMPExtensionUI.ONLY_ONE_EXTENSION_ALLOWED ? "XML"
                                                                                                          : "JSON or XML") +
                                                               " content!")
                                                 .setErrorList (aFormErrors.getListOfField (FIELD_EXTENSION)));

    // Custom properties
    {
      final SGCustomPropertyList aExistingProps = aSelectedObject != null ? aSelectedObject.getCustomProperties ()
                                                                          : null;
      final String sBodyID = aSelectedObject != null ? aSelectedObject.getID ()
                                                     : TMP_ID_PREFIX +
                                                       Integer.toString (GlobalIDFactory.getNewIntID ());

      final HCNodeList aNL = new HCNodeList ();
      final BootstrapTable aTable = aNL.addAndReturnChild (new BootstrapTable (HCCol.star (),
                                                                               HCCol.star (),
                                                                               HCCol.star (),
                                                                               HCCol.star ()));
      aTable.addHeaderRow ().addCells ("Type", "Name", "Value", "");
      aTable.setBodyID (sBodyID);

      final IRequestParamMap aCustProps = aWPEC.getRequestParamMap ().getMap (PREFIX_CUSTPROP);
      if (bFormSubmitted)
      {
        // Re-show of form
        if (aCustProps != null)
          for (final String sIdentifierRowID : aCustProps.keySet ())
            aTable.addBodyRow (_createCustomPropertyInputForm (aWPEC, null, sIdentifierRowID, aFormErrors));
      }
      else
      {
        if (aExistingProps != null)
        {
          // add all existing stored properties
          for (final SGCustomProperty aProp : aExistingProps.getSorted (Comparator.comparing (SGCustomProperty::getName)))
            aTable.addBodyRow (_createCustomPropertyInputForm (aWPEC, aProp, (String) null, aFormErrors));
        }
      }

      {
        final JSAnonymousFunction aJSAppend = new JSAnonymousFunction ();
        final JSParam aJSAppendData = aJSAppend.param ("data");
        aJSAppend.body ()
                 .add (JQuery.idRef (sBodyID)
                             .append (aJSAppendData.ref (PhotonUnifiedResponse.HtmlHelper.PROPERTY_HTML)));

        final JSPackage aOnAdd = new JSPackage ();
        aOnAdd.add (new JQueryAjaxBuilder ().url (AJAX_CREATE_CUSTPROP.getInvocationURL (aRequestScope))
                                            .data (new JSAssocArray ())
                                            .success (JSJQueryHelper.jqueryAjaxSuccessHandler (aJSAppend, null))
                                            .build ());

        aNL.addChild (new BootstrapButton ().setIcon (EDefaultIcon.PLUS)
                                            .addChild ("Add Custom Property")
                                            .setOnClick (aOnAdd));
      }

      aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("Custom Properties").setCtrl (aNL));
    }
  }

  @Override
  protected void validateAndSaveInputParameters (@NonNull final WebPageExecutionContext aWPEC,
                                                 @Nullable final ISMPServiceGroup aSelectedObject,
                                                 @NonNull final FormErrorList aFormErrors,
                                                 @NonNull final EWebPageFormAction eFormAction)
  {
    final boolean bEdit = eFormAction.isEdit ();
    final ISMPServiceGroupManager aServiceGroupMgr = SMPMetaManager.getServiceGroupMgr ();
    final IIdentifierFactory aIdentifierFactory = SMPMetaManager.getIdentifierFactory ();
    final ISMPSettings aSettings = SMPMetaManager.getSettings ();
    final Locale aDisplayLocale = aWPEC.getDisplayLocale ();

    final String sParticipantIDScheme = aWPEC.params ().getAsStringTrimmed (FIELD_PARTICIPANT_ID_SCHEME);
    final String sParticipantIDValue = aWPEC.params ().getAsStringTrimmed (FIELD_PARTICIPANT_ID_VALUE);
    IParticipantIdentifier aParticipantID = null;
    final String sOwningUserID = aWPEC.params ().getAsStringTrimmed (FIELD_OWNING_USER_ID);
    final IUser aOwningUser = PhotonSecurityManager.getUserMgr ().getUserOfID (sOwningUserID);
    final boolean bCreateInSML = aWPEC.params ().isCheckBoxChecked (PARAM_CREATE_IN_SML, aSettings.isSMLEnabled ());
    final String sExtension = aWPEC.params ().getAsStringTrimmed (FIELD_EXTENSION);

    // validations
    if (aIdentifierFactory.isParticipantIdentifierSchemeMandatory () && StringHelper.isEmpty (sParticipantIDScheme))
      aFormErrors.addFieldError (FIELD_PARTICIPANT_ID_SCHEME, "Participant ID scheme must not be empty!");
    else
      if (StringHelper.isEmpty (sParticipantIDValue))
        aFormErrors.addFieldError (FIELD_PARTICIPANT_ID_VALUE, "Participant ID value must not be empty!");
      else
      {
        aParticipantID = aIdentifierFactory.createParticipantIdentifier (sParticipantIDScheme, sParticipantIDValue);
        if (aParticipantID == null)
          aFormErrors.addFieldError (FIELD_PARTICIPANT_ID_VALUE, "The provided participant ID has an invalid syntax!");
        else
          if (!bEdit && aServiceGroupMgr.getSMPServiceGroupOfID (aParticipantID) != null)
            aFormErrors.addFieldError (FIELD_PARTICIPANT_ID_VALUE,
                                       "Another service group for the same participant ID is already present (may be case insensitive)!");
      }

    if (StringHelper.isEmpty (sOwningUserID))
      aFormErrors.addFieldError (FIELD_OWNING_USER_ID, "Owning User must not be empty!");
    else
      if (aOwningUser == null)
        aFormErrors.addFieldError (FIELD_OWNING_USER_ID, "Provided owning user does not exist!");

    if (StringHelper.isNotEmpty (sExtension))
    {
      if (SMPExtensionUI.ONLY_ONE_EXTENSION_ALLOWED)
      {
        final IMicroDocument aDoc = MicroReader.readMicroXML (sExtension);
        if (aDoc == null)
          aFormErrors.addFieldError (FIELD_EXTENSION, "The extension must be valid XML content.");
      }
      else
      {
        if (new SMPExtensionList ().setExtensionAsString (sExtension).isUnchanged ())
          aFormErrors.addFieldError (FIELD_EXTENSION, "The extension must be valid JSON or XML content.");
      }
    }

    final SGCustomPropertyList aCustomProperties = new SGCustomPropertyList ();
    {
      // Entity Identifiers
      final IRequestParamMap aCustProps = aWPEC.getRequestParamMap ().getMap (PREFIX_CUSTPROP);
      if (aCustProps != null)
        for (final String sCustPropRowID : aCustProps.keySet ())
        {
          final ICommonsMap <String, String> aCustPropRow = aCustProps.getValueMap (sCustPropRowID);
          final int nErrors2 = aFormErrors.size ();

          // Type
          final String sFieldType = RequestParamMap.getFieldName (PREFIX_CUSTPROP, sCustPropRowID, SUFFIX_TYPE);
          final String sType = aCustPropRow.get (SUFFIX_TYPE);
          final ESGCustomPropertyType eType = ESGCustomPropertyType.getFromIDOrNull (sType);
          if (eType == null)
            aFormErrors.addFieldError (sFieldType, "The type of the custom property must be provided!");

          // Name
          final String sFieldName = RequestParamMap.getFieldName (PREFIX_CUSTPROP, sCustPropRowID, SUFFIX_NAME);
          final String sName = aCustPropRow.get (SUFFIX_NAME);
          ESGPredefinedCustomProperty ePredefined = null;
          if (StringHelper.isEmpty (sName))
            aFormErrors.addFieldError (sFieldName, "The name of the custom property must be provided.");
          else
            if (!SGCustomProperty.isValidName (sName))
              aFormErrors.addFieldError (sFieldName,
                                         "The custom property name '" +
                                                     sName +
                                                     "' is invalid. Must be alphanumeric (with dot, minus, underscore), max 256 chars.");
            else
            {
              ePredefined = ESGPredefinedCustomProperty.getFromNameOrNull (sName);
              if (aCustomProperties.containsName (sName))
                aFormErrors.addFieldError (sFieldName, "Duplicate custom property name '" + sName + "'.");
            }

          // Value
          final String sFieldValue = RequestParamMap.getFieldName (PREFIX_CUSTPROP, sCustPropRowID, SUFFIX_VALUE);
          final String sValue = aCustPropRow.get (SUFFIX_VALUE);
          // Empty value is okay
          if (!SGCustomProperty.isValidValue (sValue))
            aFormErrors.addFieldError (sFieldValue,
                                       "The custom property value '" + sValue + "' is invalid. Max 256 chars.");
          else
            if (ePredefined != null && !ePredefined.isValueValid (sValue))
            {
              aFormErrors.addFieldError (sFieldValue,
                                         "The value '" +
                                                      sValue +
                                                      "' for the predefined custom property '" +
                                                      ePredefined.getDisplayText (aDisplayLocale) +
                                                      "' is invalid according to the specific rules: " +
                                                      ePredefined.getValueRuleDisplayText (aDisplayLocale));
            }

          if (aFormErrors.size () == nErrors2)
          {
            // No errors in this custom property
            aCustomProperties.add (new SGCustomProperty (eType, sName, sValue));
          }
        }
    }

    if (aFormErrors.isEmpty ())
    {
      if (bEdit)
      {
        // Edit only the internal data objects because no change to the SML is
        // necessary. Only the owner and the extension can be edited!
        try
        {
          aServiceGroupMgr.updateSMPServiceGroup (aParticipantID, aOwningUser.getID (), sExtension, aCustomProperties);
          aWPEC.postRedirectGetInternal (success ("The SMP Service Group for participant '" +
                                                  aParticipantID.getURIEncoded () +
                                                  "' was successfully updated."));
        }
        catch (final SMPServerException ex)
        {
          aWPEC.postRedirectGetInternal (error ("Error updating the SMP Service Group for participant '" +
                                                aParticipantID.getURIEncoded () +
                                                "'.").addChild (SMPCommonUI.getTechnicalDetailsUI (ex)));
        }
      }
      else
      {
        // Create the service group both locally and on the SML (if active)!
        ISMPServiceGroup aSG = null;
        Exception aCaughtEx = null;
        try
        {
          aSG = aServiceGroupMgr.createSMPServiceGroup (aOwningUser.getID (),
                                                        aParticipantID,
                                                        sExtension,
                                                        aCustomProperties,
                                                        bCreateInSML);
        }
        catch (final Exception ex)
        {
          aCaughtEx = ex;
        }
        if (aSG != null)
        {
          aWPEC.postRedirectGetInternal (success ("The new SMP Service Group for participant '" +
                                                  aParticipantID.getURIEncoded () +
                                                  "' was successfully created."));
        }
        else
        {
          aWPEC.postRedirectGetInternal (error ("Error creating the new SMP Service Group for participant '" +
                                                aParticipantID.getURIEncoded () +
                                                "'.").addChild (SMPCommonUI.getTechnicalDetailsUI (aCaughtEx)));
        }
      }
    }
  }

  private static boolean _isShowBusinessCardName ()
  {
    return SMPMetaManager.getSettings ().isDirectoryIntegrationEnabled () && SMPMetaManager.hasBusinessCardMgr ();
  }

  private static boolean _isShowDetails ()
  {
    // Counting the assigned document types, processes and endpoints is one query per row, so it is
    // only done for small installations
    return SMPMetaManager.getServiceGroupMgr ().getSMPServiceGroupCount () <= 1_000;
  }

  @NonNull
  private HCTable _createTable (@NonNull final WebPageExecutionContext aWPEC)
  {
    final Locale aDisplayLocale = aWPEC.getDisplayLocale ();
    final boolean bShowExtensionDetails = SMPWebAppConfiguration.isServiceGroupsExtensionsShow ();
    final boolean bShowBusinessCardName = _isShowBusinessCardName ();
    final boolean bShowDetails = _isShowDetails ();

    // Only the participant ID and the owner exist as columns in the data store - everything else is
    // derived and can therefore not be sorted by
    return new HCTable (new DTCol ("Participant ID").setName (ESMPServiceGroupColumn.PARTICIPANT_ID.getID ()),
                        new DTCol ("Owner").setName (ESMPServiceGroupColumn.OWNER.getID ()),
                        bShowBusinessCardName ? new DTCol ("Business Card Name").setOrderable (false) : null,
                        new DTCol (span (bShowExtensionDetails ? "Ext" : "Ext?").setTitle ("Is an Extension present?"))
                                                                                                                       .setOrderable (false),
                        new DTCol ("Properties").setDisplayType (EDTColType.INT, aDisplayLocale).setOrderable (false),
                        bShowDetails ? new DTCol (span ("Docs").setTitle ("Number of assigned document types")).setDisplayType (EDTColType.INT,
                                                                                                                                aDisplayLocale)
                                                                                                               .setOrderable (false)
                                     : null,
                        bShowDetails ? new DTCol (span ("Procs").setTitle ("Number of assigned processes")).setDisplayType (EDTColType.INT,
                                                                                                                            aDisplayLocale)
                                                                                                           .setOrderable (false)
                                     : null,
                        bShowDetails ? new DTCol (span ("EPs").setTitle ("Number of assigned endpoints")).setDisplayType (EDTColType.INT,
                                                                                                                          aDisplayLocale)
                                                                                                         .setOrderable (false)
                                     : null,
                        new BootstrapDTColAction (aDisplayLocale).setOrderable (false)).setID (getID ());
  }

  /**
   * Provide the rows of a single page. Only the entries of the requested page are queried from the
   * manager - nothing is kept in the session.
   *
   * @param aRequest
   *        The DataTables request. May not be <code>null</code>.
   * @param aRequestScope
   *        The current request scope. May not be <code>null</code>.
   * @return Never <code>null</code>.
   */
  @NonNull
  private DataTablesOnDemandResult _getOnDemandData (@NonNull final DataTablesOnDemandRequest aRequest,
                                                     @NonNull final IRequestWebScopeWithoutResponse aRequestScope)
  {
    final WebPageExecutionContext aWPEC = new WebPageExecutionContext (LayoutExecutionContext.createForAjaxOrAction (aRequestScope),
                                                                       this);
    final Locale aDisplayLocale = aWPEC.getDisplayLocale ();
    final ISMPServiceGroupManager aServiceGroupMgr = SMPMetaManager.getServiceGroupMgr ();
    final ISMPServiceInformationManager aServiceInfoMgr = SMPMetaManager.getServiceInformationMgr ();
    final ISMPBusinessCardManager aBCMgr = SMPMetaManager.getBusinessCardMgr ();
    final boolean bShowExtensionDetails = SMPWebAppConfiguration.isServiceGroupsExtensionsShow ();
    final boolean bShowBusinessCardName = _isShowBusinessCardName ();
    final boolean bShowDetails = _isShowDetails ();
    final String sSearchText = aRequest.getSearchText ();

    try
    {
      // Use a username cache to avoid too many DB queries
      final SMPOwnerNameCache aOwnerNameCache = new SMPOwnerNameCache ();
      final SMPRestDataProvider aRDP = new SMPRestDataProvider (aRequestScope);
      final ICommonsList <HCRow> aRows = new CommonsArrayList <> ();

      for (final ISMPServiceGroup aCurObject : aServiceGroupMgr.getAllSMPServiceGroups (aRequest.getPagingSpec (),
                                                                                        sSearchText))
      {
        final ISimpleURL aViewLink = createViewURL (aWPEC, aCurObject.getID ());
        final IParticipantIdentifier aCurPI = aCurObject.getParticipantIdentifier ();
        final String sDisplayName = aCurPI.getURIEncoded ();

        final HCRow aRow = new HCRow ();
        aRow.addCell (new HCA (aViewLink).addChild (sDisplayName));
        aRow.addCell (aOwnerNameCache.getFromCache (aCurObject.getOwnerID ()));
        if (bShowBusinessCardName)
        {
          IHCNode aName = null;
          final ISMPBusinessCard aBC = aBCMgr.getSMPBusinessCardOfID (aCurPI);
          if (aBC != null)
          {
            final SMPBusinessCardEntity aEntity = aBC.getEntityAtIndex (0);
            if (aEntity != null && aEntity.names ().isNotEmpty ())
              aName = HCTextNode.createOnDemand (aEntity.names ().getFirstOrNull ().getName ());
          }
          aRow.addCell (aName);
        }
        if (bShowExtensionDetails)
        {
          if (aCurObject.getExtensions ().extensions ().isNotEmpty ())
            aRow.addCell (SMPExtensionUI.getSerializedExtensions (aCurObject.getExtensions ()));
          else
            aRow.addCell ();
        }
        else
        {
          aRow.addCell (EPhotonCoreText.getYesOrNo (aCurObject.getExtensions ().extensions ().isNotEmpty (),
                                                    aDisplayLocale));
        }

        aRow.addCell (Integer.toString (aCurObject.getCustomPropertyCount ()));

        if (bShowDetails)
        {
          int nProcesses = 0;
          int nEndpoints = 0;
          final ICommonsList <ISMPServiceInformation> aSIs = aServiceInfoMgr.getAllSMPServiceInformationOfServiceGroup (aCurPI);
          for (final ISMPServiceInformation aSI : aSIs)
          {
            nProcesses += aSI.getProcessCount ();
            nEndpoints += aSI.getTotalEndpointCount ();
          }

          aRow.addCell (Integer.toString (aSIs.size ()));
          aRow.addCell (Integer.toString (nProcesses));
          aRow.addCell (Integer.toString (nEndpoints));
        }

        // Add the action cell
        final HCNodeList aActions = new HCNodeList ();
        aActions.addChildren (createEditLink (aWPEC, aCurObject, "Edit " + sDisplayName),
                              new HCTextNode (" "),
                              createCopyLink (aWPEC, aCurObject, "Copy " + sDisplayName),
                              new HCTextNode (" "),
                              createDeleteLink (aWPEC, aCurObject, "Delete " + sDisplayName),
                              new HCTextNode (" "),
                              new HCA (new SimpleURL (aRDP.getServiceGroupHref (aCurPI))).setTitle ("Perform SMP query on " +
                                                                                                    sDisplayName)
                                                                                         .setTargetBlank ()
                                                                                         .addChild (EFontAwesome6Icon.UP_RIGHT_FROM_SQUARE.getAsNode ()));
        aRow.addCell (aActions);
        aRows.add (aRow);
      }

      return new DataTablesOnDemandResult (aServiceGroupMgr.getSMPServiceGroupCount (),
                                           aServiceGroupMgr.getSMPServiceGroupCount (sSearchText),
                                           aRows);
    }
    catch (final RuntimeException ex)
    {
      // E.g. MongoDB having invalid Participant IDs in the DB
      final String sError = "Internal Error listing all Service Groups";
      LOGGER.error (sError, ex);
      SMPInternalErrorHandler.createInternalErrorBuilder ()
                             .addErrorMessage (sError)
                             .setFromWebExecutionContext (aWPEC)
                             .setThrowable (ex)
                             .handle ();
      return DataTablesOnDemandResult.createEmpty ();
    }
  }

  @Override
  protected void showListOfExistingObjects (@NonNull final WebPageExecutionContext aWPEC)
  {
    final HCNodeList aNodeList = aWPEC.getNodeList ();
    final ISMPServiceGroupManager aServiceGroupMgr = SMPMetaManager.getServiceGroupMgr ();
    final ISMPSettings aSettings = SMPMetaManager.getSettings ();

    EFontAwesome6Icon.registerResourcesForThisRequest ();

    final long nTotalServiceGroupCount = aServiceGroupMgr.getSMPServiceGroupCount ();

    final BootstrapButtonToolbar aToolbar = new BootstrapButtonToolbar (aWPEC);
    aToolbar.addButton ("Create new Service group", createCreateURL (aWPEC), EDefaultIcon.NEW);
    aToolbar.addButton ("Refresh", aWPEC.getSelfHref (), EDefaultIcon.REFRESH);
    if (aSettings.isSMLRequired () || aSettings.isSMLEnabled ())
    {
      // Disable button if no SML DNS zone is configured
      // Disable button if no service group is present
      final boolean bTooMany = nTotalServiceGroupCount > 10_000;
      aToolbar.addAndReturnButton ("Check DNS state" + (bTooMany ? " (too many entries)" : ""),
                                   aWPEC.getSelfHref ().add (CPageParam.PARAM_ACTION, ACTION_CHECK_DNS),
                                   EDefaultIcon.MAGNIFIER)
              .setDisabled (aSettings.getSMLDNSZone () == null ||
                            nTotalServiceGroupCount <= 0 ||
                            bTooMany ||
                            !aSettings.isSMLEnabled ());
    }
    aNodeList.addChild (aToolbar);

    // The rows are filled by the AJAX function only
    final HCTable aTable = _createTable (aWPEC);
    final DataTables aDataTables = BootstrapDataTables.createDefaultDataTables (aWPEC, aTable);
    DataTablesOnDemandHelper.applyOnDemandMode (aDataTables,
                                                aTable,
                                                m_aAjaxOnDemand,
                                                aWPEC.getRequestScope (),
                                                ESMPServiceGroupColumn.values ());
    aNodeList.addChild (aTable).addChild (aDataTables);
  }
}
