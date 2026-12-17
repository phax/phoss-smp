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
package com.helger.phoss.smp.ui;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.concurrent.Immutable;
import com.helger.phoss.smp.app.SMPWebAppConfiguration;
import com.helger.phoss.smp.config.SMPServerConfiguration;
import com.helger.phoss.smp.domain.SMPMetaManager;
import com.helger.phoss.smp.settings.ISMPSettings;
import com.helger.photon.bootstrap5.pages.BootstrapPagesHelp;
import com.helger.photon.bootstrap5.pages.BootstrapWebPageHelpRenderer;
import com.helger.photon.icon.fontawesome6.EFontAwesome6Icon;
import com.helger.photon.security.login.LoggedInUserManager;
import com.helger.photon.security.mgr.PhotonSecurityManager;
import com.helger.photon.security.usersettings.UserSettingsHelper;
import com.helger.photon.uicore.page.help.IWebPageHelpProvider;
import com.helger.photon.uicore.page.help.MarkdownClassPathWebPageHelpProvider;
import com.helger.photon.uicore.page.help.WebPageHelpProviderList;
import com.helger.photon.uicore.page.help.WebPageHelpSettings;

/**
 * Configures the help texts of the management GUI. The help text of a page is a Markdown file in
 * the class path at <code>smp/help/{language}/{helpID}.md</code>, where the help ID is the page ID
 * by default. If no file exists for the language of the display locale, the English one is used. The
 * admin pages provided by ph-oton-bootstrap5 (e.g. user and role management) use the help texts of
 * {@link BootstrapPagesHelp}, unless an SMP help text with the same help ID exists. Pages without a
 * help text show no help. The help is added to each page by ph-oton (see
 * {@link WebPageHelpSettings}).
 * <p>
 * The help text is shown in a box above the page content, that can be collapsed and expanded with
 * the chevron in its header. If the extended help is enabled (see {@link #isExtendedHelpEnabled()}),
 * the box is initially expanded, otherwise it is initially collapsed.
 * </p>
 * The following placeholders are replaced in the help texts:
 * <ul>
 * <li><code>${DirectoryName}</code> - the configured name of the Directory (see
 * {@link SMPWebAppConfiguration#getDirectoryName()})</li>
 * <li><code>${ExportRetention}</code> - how long the Service Group exports are kept, e.g.
 * "automatically deleted after 30 days" (see {@link SMPServerConfiguration#getExportRetentionDays()})</li>
 * </ul>
 *
 * @author Philip Helger
 * @since 8.9.0
 */
@Immutable
public final class SMPHelpUI
{
  public static final String HELP_BASE_PATH = "smp/help/";
  public static final String DEFAULT_LANGUAGE = "en";
  public static final String PLACEHOLDER_DIRECTORY_NAME = "DirectoryName";
  public static final String PLACEHOLDER_EXPORT_RETENTION = "ExportRetention";
  /** The key of the per-user setting for the extended help */
  public static final String USER_SETTING_EXTENDED_HELP = "smp.ui.extendedhelp.enabled";

  private static final MarkdownClassPathWebPageHelpProvider HELP_PROVIDER = new MarkdownClassPathWebPageHelpProvider (HELP_BASE_PATH,
                                                                                                                      SMPHelpUI.class.getClassLoader (),
                                                                                                                      DEFAULT_LANGUAGE).addPlaceholder (PLACEHOLDER_DIRECTORY_NAME,
                                                                                                                                                        SMPWebAppConfiguration::getDirectoryName)
                                                                                                                                      .addPlaceholder (PLACEHOLDER_EXPORT_RETENTION,
                                                                                                                                                       SMPHelpUI::_getExportRetention);

  /** The SMP help texts first, so that they may override the help texts of ph-oton-bootstrap5 */
  private static final IWebPageHelpProvider ALL_HELP_PROVIDER = new WebPageHelpProviderList (HELP_PROVIDER,
                                                                                             BootstrapPagesHelp.getHelpProvider ());

  private SMPHelpUI ()
  {}

  @NonNull
  private static String _getExportRetention ()
  {
    final int nRetentionDays = SMPServerConfiguration.getExportRetentionDays ();
    if (nRetentionDays > 0)
      return "automatically deleted after " + nRetentionDays + " days";
    return "never deleted automatically";
  }

  /**
   * @return The help provider for the SMP specific help texts only. Never <code>null</code>.
   * @see #getAllHelpProvider()
   */
  @NonNull
  public static MarkdownClassPathWebPageHelpProvider getHelpProvider ()
  {
    return HELP_PROVIDER;
  }

  /**
   * @return The help provider of the management GUI, that combines the SMP specific help texts and
   *         the help texts of the ph-oton-bootstrap5 admin pages. Never <code>null</code>.
   */
  @NonNull
  public static IWebPageHelpProvider getAllHelpProvider ()
  {
    return ALL_HELP_PROVIDER;
  }

  /**
   * Check if the extended help texts should be shown expanded. The fallback chain of
   * {@link UserSettingsHelper} is used: a value in the current session, the setting
   * {@link #USER_SETTING_EXTENDED_HELP} of the logged in user, and finally the global setting
   * {@link ISMPSettings#isExtendedHelpEnabled()}.
   *
   * @return <code>true</code> if the extended help texts should be shown expanded.
   */
  public static boolean isExtendedHelpEnabled ()
  {
    return UserSettingsHelper.getEffectiveValueAsBoolean (USER_SETTING_EXTENDED_HELP,
                                                          LoggedInUserManager.getInstance (),
                                                          SMPMetaManager.getSettings ().isExtendedHelpEnabled ());
  }

  /**
   * Enable or disable the extended help texts for the logged in user. This overrides the global
   * setting {@link ISMPSettings#isExtendedHelpEnabled()} for that user. If no user is logged in,
   * nothing happens.
   *
   * @param bExtendedHelpEnabled
   *        <code>true</code> to show the extended help texts expanded, <code>false</code> to show
   *        them collapsed.
   */
  public static void setExtendedHelpEnabled (final boolean bExtendedHelpEnabled)
  {
    final String sUserID = LoggedInUserManager.getInstance ().getCurrentUserID ();
    if (sUserID != null)
      PhotonSecurityManager.getUserSettingsMgr ()
                           .setUserSetting (sUserID, USER_SETTING_EXTENDED_HELP, Boolean.toString (bExtendedHelpEnabled));
  }

  /**
   * Register the help provider and the help renderer of the management GUI.
   */
  public static void init ()
  {
    WebPageHelpSettings.setHelpProvider (ALL_HELP_PROVIDER);
    WebPageHelpSettings.setHelpRenderer (new BootstrapWebPageHelpRenderer ().setExpandedPredicate (x -> isExtendedHelpEnabled ())
                                                                            .setChevronIcon (EFontAwesome6Icon.CHEVRON_DOWN::getAsNode));
  }
}
