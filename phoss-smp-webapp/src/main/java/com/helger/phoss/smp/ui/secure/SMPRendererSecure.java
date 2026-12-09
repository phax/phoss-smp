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

import com.helger.base.debug.GlobalDebug;
import com.helger.base.string.StringHelper;
import com.helger.config.fallback.IConfigWithFallback;
import com.helger.html.hc.IHCNode;
import com.helger.html.hc.html.grouping.HCDiv;
import com.helger.html.hc.html.textlevel.HCA;
import com.helger.html.hc.html.textlevel.HCSpan;
import com.helger.html.hc.html.textlevel.HCStrong;
import com.helger.html.hc.impl.HCNodeList;
import com.helger.html.jquery.JQueryAjaxBuilder;
import com.helger.html.jscode.JSAnonymousFunction;
import com.helger.html.jscode.html.JSHtml;
import com.helger.http.EHttpMethod;
import com.helger.peppol.sml.ISMLInfo;
import com.helger.phoss.smp.ESMPRESTType;
import com.helger.phoss.smp.app.CSMP;
import com.helger.phoss.smp.config.SMPConfigProvider;
import com.helger.phoss.smp.config.SMPServerConfiguration;
import com.helger.phoss.smp.domain.SMPMetaManager;
import com.helger.phoss.smp.security.SMPKeyManager;
import com.helger.phoss.smp.servlet.SMPLogoutServlet;
import com.helger.phoss.smp.settings.ISMPSettings;
import com.helger.phoss.smp.ui.SMPHelpUI;
import com.helger.phoss.smp.ui.ajax.CAjax;
import com.helger.phoss.smp.ui.pub.SMPRendererPublic;
import com.helger.photon.app.url.LinkHelper;
import com.helger.photon.bootstrap5.CBootstrapCSS;
import com.helger.photon.bootstrap5.alert.BootstrapSuccessBox;
import com.helger.photon.bootstrap5.alert.EBootstrapAlertType;
import com.helger.photon.bootstrap5.breadcrumb.BootstrapBreadcrumb;
import com.helger.photon.bootstrap5.breadcrumb.BootstrapBreadcrumbProvider;
import com.helger.photon.bootstrap5.button.BootstrapButton;
import com.helger.photon.bootstrap5.button.EBootstrapButtonType;
import com.helger.photon.bootstrap5.layout.BootstrapContainer;
import com.helger.photon.bootstrap5.navbar.BootstrapNavbar;
import com.helger.photon.bootstrap5.navbar.BootstrapNavbarToggleable;
import com.helger.photon.bootstrap5.uictrls.ext.BootstrapMenuItemRenderer;
import com.helger.photon.bootstrap5.uictrls.ext.BootstrapPageRenderer;
import com.helger.photon.core.EPhotonCoreText;
import com.helger.photon.core.execcontext.ILayoutExecutionContext;
import com.helger.photon.core.html.CLayout;
import com.helger.photon.core.servlet.AbstractPublicApplicationServlet;
import com.helger.photon.security.user.IUser;
import com.helger.photon.security.util.SecurityHelper;
import com.helger.photon.uicore.icon.EDefaultIcon;
import com.helger.url.ISimpleURL;
import com.helger.url.protocol.EURLProtocol;
import com.helger.web.scope.IRequestWebScopeWithoutResponse;

/**
 * The viewport renderer (menu + content area)
 *
 * @author Philip Helger
 */
public final class SMPRendererSecure
{
  private SMPRendererSecure ()
  {}

  @NonNull
  private static IHCNode _getNavbar (@NonNull final ILayoutExecutionContext aLEC)
  {
    final Locale aDisplayLocale = aLEC.getDisplayLocale ();
    final IRequestWebScopeWithoutResponse aRequestScope = aLEC.getRequestScope ();

    final ISimpleURL aLinkToStartPage = aLEC.getLinkToMenuItem (aLEC.getMenuTree ().getDefaultMenuItemID ());

    final BootstrapNavbar aNavbar = new BootstrapNavbar ();
    aNavbar.addBrand (SMPRendererPublic.createLogo (aLEC), aLinkToStartPage);
    aNavbar.addBrand (new HCSpan ().addChild (CSMP.getApplicationSuffix () + " Administration"), aLinkToStartPage);
    aNavbar.addAndReturnText ().addChild (" [" + SMPServerConfiguration.getSMLSMPID () + "]");

    final BootstrapNavbarToggleable aToggleable = aNavbar.addAndReturnToggleable ();

    {
      // Toggle extended help for the current user
      final boolean bExtendedHelp = SMPHelpUI.isExtendedHelpEnabled ();
      final JSAnonymousFunction aOnSuccess = new JSAnonymousFunction ();
      aOnSuccess.body ().add (JSHtml.windowLocationReload ());
      aToggleable.addChild (new BootstrapButton (bExtendedHelp ? EBootstrapButtonType.INFO
                                                               : EBootstrapButtonType.OUTLINE_INFO).addClass (CBootstrapCSS.MS_AUTO)
                                                                                                   .addClass (CBootstrapCSS.ME_2)
                                                                                                   .setIcon (EDefaultIcon.HELP)
                                                                                                   .setTitle (bExtendedHelp ? "Hide the extended help texts for your user"
                                                                                                                            : "Show the extended help texts for your user")
                                                                                                   .setOnClick (new JQueryAjaxBuilder ().url (CAjax.FUNCTION_TOGGLE_EXTENDED_HELP.getInvocationURL (aRequestScope))
                                                                                                                                        .method (EHttpMethod.POST)
                                                                                                                                        .success (aOnSuccess)
                                                                                                                                        .build ())
                                                                                                   .addChild (bExtendedHelp ? "Extended help: on"
                                                                                                                            : "Extended help: off"));

      aToggleable.addChild (new BootstrapButton ().addClass (CBootstrapCSS.ME_2)
                                                  .setOnClick (LinkHelper.getURLWithContext (AbstractPublicApplicationServlet.SERVLET_DEFAULT_PATH +
                                                                                             "/"))
                                                  .addChild ("Goto public view"));

      final IUser aUser = aLEC.getLoggedInUser ();
      aToggleable.addAndReturnText ()
                 .addClass (CBootstrapCSS.MX_2)
                 .addChild ("Logged in as ")
                 .addChild (new HCStrong ().addChild (SecurityHelper.getUserDisplayName (aUser, aDisplayLocale)));
      aToggleable.addChild (new BootstrapButton ().addClass (CBootstrapCSS.MX_2)
                                                  .setOnClick (LinkHelper.getURLWithContext (aRequestScope,
                                                                                             SMPLogoutServlet.SERVLET_DEFAULT_PATH))
                                                  .addChild (EPhotonCoreText.LOGIN_LOGOUT.getDisplayText (aDisplayLocale)));
    }
    return aNavbar;
  }

  @NonNull
  public static IHCNode getMenuContent (@NonNull final ILayoutExecutionContext aLEC)
  {
    final IRequestWebScopeWithoutResponse aRequestScope = aLEC.getRequestScope ();
    final HCNodeList ret = new HCNodeList ();
    final ISMPSettings aSettings = SMPMetaManager.getSettings ();

    // Main menu in the left
    ret.addChild (BootstrapMenuItemRenderer.createSideBarMenu (aLEC));

    // Small box with general information
    final BootstrapSuccessBox aBox = new BootstrapSuccessBox ().addClass (CBootstrapCSS.MT_2);

    if (SMPMetaManager.getInstance ().getBackendConnectionState ().isFalse ())
    {
      aBox.addChild (new HCDiv ().addChild (EDefaultIcon.NO.getAsNode ())
                                 .addChild (" No database connection: ")
                                 .addChild (new HCA (CAjax.FUNCTION_BACKEND_CONNECTION_RESET.getInvocationURL (aRequestScope)).addChild ("Retry")));
      aBox.setType (EBootstrapAlertType.DANGER);
    }

    // Information on SML usage
    if (aSettings.isSMLEnabled ())
    {
      aBox.addChild (new HCDiv ().addChild (EDefaultIcon.YES.getAsNode ()).addChild (" SML connection is configured."));
      if (aSettings.getSMLInfo () == null)
      {
        aBox.addChild (new HCDiv ().addChild (EDefaultIcon.NO.getAsNode ())
                                   .addChild (" No SML is selected. ")
                                   .addChild (new HCA (aLEC.getLinkToMenuItem (CMenuSecure.MENU_SMP_SETTINGS)).addChild ("Fix me")));
        aBox.setType (EBootstrapAlertType.DANGER);
      }
    }
    else
    {
      // Warn only if SML is needed
      if (aSettings.isSMLRequired ())
      {
        aBox.addChild (new HCDiv ().addChild (EDefaultIcon.NO.getAsNode ())
                                   .addChild (" SML connection is NOT enabled. ")
                                   .addChild (new HCA (aLEC.getLinkToMenuItem (CMenuSecure.MENU_SMP_SETTINGS)).addChild ("Fix me")));
        aBox.setTypeIfWorse (EBootstrapAlertType.WARNING);
      }
    }

    if (aSettings.isDirectoryIntegrationRequired ())
    {
      if (aSettings.isDirectoryIntegrationEnabled ())
      {
        aBox.addChild (new HCDiv ().addChild (EDefaultIcon.YES.getAsNode ())
                                   .addChild (" Directory support is enabled."));
        if (StringHelper.isEmpty (aSettings.getDirectoryHostName ()))
        {
          aBox.addChild (new HCDiv ().addChild (EDefaultIcon.NO.getAsNode ())
                                     .addChild (" No Directory host is provided. ")
                                     .addChild (new HCA (aLEC.getLinkToMenuItem (CMenuSecure.MENU_SMP_SETTINGS)).addChild ("Fix me")));
          aBox.setType (EBootstrapAlertType.DANGER);
        }
      }
      else
      {
        // Warn only if Directory is needed
        aBox.addChild (new HCDiv ().addChild (EDefaultIcon.NO.getAsNode ())
                                   .addChild (" Directory support is NOT enabled. ")
                                   .addChild (new HCA (aLEC.getLinkToMenuItem (CMenuSecure.MENU_SMP_SETTINGS)).addChild ("Fix me")));
        aBox.setTypeIfWorse (EBootstrapAlertType.WARNING);
      }
    }

    // Information on certificate
    if (!SMPKeyManager.isKeyStoreValid ())
    {
      aBox.addChild (new HCDiv ().addChild (EDefaultIcon.NO.getAsNode ())
                                 .addChild (" Certificate configuration is invalid"));
      aBox.setType (EBootstrapAlertType.DANGER);
    }

    // Info, mainly for support purposes
    {
      final SecureSessionState aSSS = SecureSessionState.getInstance ();
      if (aSSS.isHttpProxyEnabled ())
        aBox.addChild (new HCDiv ().addChild (EDefaultIcon.INFO.getAsNode ()).addChild (" HTTP proxy is enabled"));
      if (aSSS.isHttpsProxyEnabled ())
        aBox.addChild (new HCDiv ().addChild (EDefaultIcon.INFO.getAsNode ()).addChild (" HTTPS proxy is enabled"));
    }

    final ESMPRESTType eRESTType = SMPServerConfiguration.getRESTType ();
    if (eRESTType == ESMPRESTType.PEPPOL)
    {
      final String sPublicURL = SMPServerConfiguration.getPublicServerURL ();
      if (StringHelper.isNotEmpty (sPublicURL))
      {
        if (!EURLProtocol.HTTPS.isUsedInURL (sPublicURL) && !GlobalDebug.isDebugMode ())
        {
          aBox.addChild (new HCDiv ().addChild (EDefaultIcon.NO.getAsNode ())
                                     .addChild (" Server is not configured with https"));
          aBox.setType (EBootstrapAlertType.DANGER);
        }
      }

      // Check for SML Insourcing 2026
      final ISMLInfo aSmlInfo = aSettings.getSMLInfo ();
      if (aSmlInfo != null && aSettings.isSMLEnabled ())
      {
        if (CSMP.isOldPeppolSml (aSmlInfo))
        {
          aBox.addChild (new HCDiv ().addChild (EDefaultIcon.NO.getAsNode ())
                                     .addChild (" SML still uses old EC DNS Zone. ")
                                     .addChild (new HCA (aLEC.getLinkToMenuItem (CMenuSecure.MENU_SMP_SETTINGS)).addChild ("Fix me")));
          aBox.setType (EBootstrapAlertType.DANGER);
        }
      }
    }

    ret.addChild (aBox);

    return ret;
  }

  @NonNull
  public static IHCNode getContent (@NonNull final ILayoutExecutionContext aLEC)
  {
    final HCNodeList ret = new HCNodeList ();

    final BootstrapContainer aOuterContainer = ret.addAndReturnChild (new BootstrapContainer ().setFluid (true));

    // Header
    aOuterContainer.addChild (_getNavbar (aLEC));

    // Breadcrumbs
    if (false)
    {
      final BootstrapBreadcrumb aBreadcrumbs = BootstrapBreadcrumbProvider.createBreadcrumb (aLEC);
      aBreadcrumbs.addClasses (CBootstrapCSS.D_NONE, CBootstrapCSS.D_SM_BLOCK);
      aOuterContainer.addChild (aBreadcrumbs);
    }

    // Content
    {
      final HCDiv aRow = aOuterContainer.addAndReturnChild (new HCDiv ().addClass (CBootstrapCSS.D_MD_FLEX)
                                                                        .addClass (CBootstrapCSS.MT_2));
      final HCDiv aCol1 = aRow.addAndReturnChild (new HCDiv ().addClass (CBootstrapCSS.D_MD_FLEX)
                                                              .addClass (CBootstrapCSS.ME_2));
      final HCDiv aCol2 = aRow.addAndReturnChild (new HCDiv ().addClass (CBootstrapCSS.FLEX_FILL));

      // left

      // We need a wrapper span for easy AJAX content replacement
      aCol1.addClass (CBootstrapCSS.D_PRINT_NONE)
           .addChild (new HCSpan ().setID (CLayout.LAYOUT_AREAID_MENU).addChild (getMenuContent (aLEC)));
      aCol1.addChild (new HCDiv ().setID (CLayout.LAYOUT_AREAID_SPECIAL));

      // content - determine is exactly same as for view
      aCol2.addChild (BootstrapPageRenderer.getPageContent (aLEC));
    }

    final IConfigWithFallback aConfig = SMPConfigProvider.getConfig ();
    aOuterContainer.addChild (SMPRendererPublic.createDefaultFooter (aConfig.getAsBoolean ("webapp.secure.showappname",
                                                                                           true),
                                                                     aConfig.getAsBoolean ("webapp.secure.showsource",
                                                                                           true),
                                                                     aConfig.getAsBoolean ("webapp.secure.showauthor",
                                                                                           true)));

    return ret;
  }
}
