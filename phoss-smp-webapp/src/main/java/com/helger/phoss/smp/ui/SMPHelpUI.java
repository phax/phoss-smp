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

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.Nonempty;
import com.helger.annotation.concurrent.Immutable;
import com.helger.base.io.stream.StreamHelper;
import com.helger.base.string.StringHelper;
import com.helger.base.string.StringReplace;
import com.helger.html.css.DefaultCSSClassProvider;
import com.helger.html.css.ICSSClassProvider;
import com.helger.html.hc.IHCNode;
import com.helger.html.hc.html.grouping.HCDiv;
import com.helger.html.hc.html.textlevel.HCSpan;
import com.helger.html.hc.impl.HCNodeList;
import com.helger.io.resource.ClassPathResource;
import com.helger.phoss.smp.app.SMPWebAppConfiguration;
import com.helger.phoss.smp.ui.secure.SecureSessionState;
import com.helger.photon.bootstrap5.CBootstrapCSS;
import com.helger.photon.bootstrap5.alert.BootstrapInfoBox;
import com.helger.photon.bootstrap5.button.BootstrapButton;
import com.helger.photon.bootstrap5.button.EBootstrapButtonType;
import com.helger.photon.bootstrap5.utils.BootstrapCollapseHelper;
import com.helger.photon.icon.fontawesome6.EFontAwesome6Icon;
import com.helger.photon.markdown.MarkdownConfiguration;
import com.helger.photon.markdown.MarkdownProcessor;
import com.helger.photon.uicore.icon.EDefaultIcon;
import com.helger.photon.uicore.page.WebPageExecutionContext;

/**
 * Helper class for the help texts of the management GUI. The help text of a page is a Markdown
 * file in the class path at <code>smp/help/{language}/{pageID}.md</code>. If no file exists for the
 * language of the display locale, the English one is used. Pages without a help file show no help.
 * <p>
 * The help text is shown in a box above the page content, that can be collapsed and expanded with
 * the chevron in its header. If the extended help is enabled for the current session (see
 * {@link SecureSessionState#isExtendedHelpEnabled()}), the box is initially expanded, otherwise it
 * is initially collapsed.
 * </p>
 * The following placeholders are replaced in the help texts:
 * <ul>
 * <li><code>${DirectoryName}</code> - the configured name of the Directory (see
 * {@link SMPWebAppConfiguration#getDirectoryName()})</li>
 * </ul>
 *
 * @author Philip Helger
 * @since 8.9.0
 */
@Immutable
public final class SMPHelpUI
{
  public static final String PLACEHOLDER_DIRECTORY_NAME = "${DirectoryName}";

  private static final ICSSClassProvider CSS_CLASS_HELP_TOGGLE = DefaultCSSClassProvider.create ("smp-help-toggle");
  private static final ICSSClassProvider CSS_CLASS_HELP_CHEVRON = DefaultCSSClassProvider.create ("smp-help-chevron");

  private static final String HELP_BASE_PATH = "smp/help/";
  private static final String DEFAULT_LANGUAGE = "en";
  private static final Logger LOGGER = LoggerFactory.getLogger (SMPHelpUI.class);

  // Cache for the raw Markdown texts. The empty string means "no help text".
  private static final Map <String, String> CACHE = new ConcurrentHashMap <> ();

  private SMPHelpUI ()
  {}

  @NonNull
  private static String _readHelpText (@NonNull final String sPath)
  {
    final ClassPathResource aRes = new ClassPathResource (sPath, SMPHelpUI.class.getClassLoader ());
    if (!aRes.exists ())
      return "";

    final String ret = StreamHelper.getAllBytesAsString (aRes, StandardCharsets.UTF_8);
    if (ret == null)
    {
      LOGGER.warn ("Failed to read help text from '" + sPath + "'");
      return "";
    }
    LOGGER.info ("Read help text from '" + sPath + "'");
    return ret;
  }

  @NonNull
  private static String _getCachedHelpText (@NonNull final String sLanguage, @NonNull final String sPageID)
  {
    final String sPath = HELP_BASE_PATH + sLanguage + "/" + sPageID + ".md";
    return CACHE.computeIfAbsent (sPath, SMPHelpUI::_readHelpText);
  }

  /**
   * Get the raw Markdown help text of a page, with all placeholders replaced.
   *
   * @param sPageID
   *        The ID of the page. May not be <code>null</code>.
   * @param aDisplayLocale
   *        The display locale to use. May not be <code>null</code>.
   * @return <code>null</code> if no help text is available for the page.
   */
  @Nullable
  public static String getPageHelpText (@NonNull @Nonempty final String sPageID, @NonNull final Locale aDisplayLocale)
  {
    String sText = "";
    final String sLanguage = aDisplayLocale.getLanguage ();
    if (StringHelper.isNotEmpty (sLanguage) && !DEFAULT_LANGUAGE.equals (sLanguage))
      sText = _getCachedHelpText (sLanguage, sPageID);
    if (sText.isEmpty ())
      sText = _getCachedHelpText (DEFAULT_LANGUAGE, sPageID);
    if (StringHelper.isBlank (sText))
      return null;

    return StringReplace.replaceAll (sText, PLACEHOLDER_DIRECTORY_NAME, SMPWebAppConfiguration.getDirectoryName ());
  }

  /**
   * Render the help text of a page as HTML.
   *
   * @param sPageID
   *        The ID of the page. May not be <code>null</code>.
   * @param aDisplayLocale
   *        The display locale to use. May not be <code>null</code>.
   * @return <code>null</code> if no help text is available for the page.
   */
  @Nullable
  public static HCNodeList getPageHelpNode (@NonNull @Nonempty final String sPageID,
                                            @NonNull final Locale aDisplayLocale)
  {
    final String sText = getPageHelpText (sPageID, aDisplayLocale);
    if (sText == null)
      return null;

    try
    {
      return new MarkdownProcessor (MarkdownConfiguration.DEFAULT_EXTENSIONS).process (sText).getNodeList ();
    }
    catch (final IOException ex)
    {
      throw new UncheckedIOException ("Failed to process the help text of page '" + sPageID + "'", ex);
    }
  }

  /**
   * @return <code>true</code> if the extended help texts should be shown in the current session.
   */
  public static boolean isExtendedHelpEnabled ()
  {
    return SecureSessionState.getInstance ().isExtendedHelpEnabled ();
  }

  /**
   * Add the help of the provided page to the node list of the web page execution context. Nothing
   * happens if the page has no help text.
   *
   * @param aWPEC
   *        The web page execution context. May not be <code>null</code>.
   * @param sPageID
   *        The ID of the page. May not be <code>null</code>.
   */
  public static void addPageHelp (@NonNull final WebPageExecutionContext aWPEC, @NonNull @Nonempty final String sPageID)
  {
    final IHCNode aHelpNode = getPageHelpNode (sPageID, aWPEC.getDisplayLocale ());
    if (aHelpNode == null)
      return;

    // The header toggles the body; the chevron is rotated via CSS
    final BootstrapButton aToggle = new BootstrapButton (EBootstrapButtonType.LINK).addClasses (CSS_CLASS_HELP_TOGGLE,
                                                                                                CBootstrapCSS.P_0,
                                                                                                CBootstrapCSS.W_100,
                                                                                                CBootstrapCSS.D_FLEX,
                                                                                                CBootstrapCSS.ALIGN_ITEMS_CENTER,
                                                                                                CBootstrapCSS.TEXT_START)
                                                                                   .addChild (EDefaultIcon.HELP.getAsNode ())
                                                                                   .addChild (new HCSpan ().addClass (CBootstrapCSS.MS_2)
                                                                                                           .addChild ("Help on this page"))
                                                                                   .addChild (EFontAwesome6Icon.CHEVRON_DOWN.getAsNode ()
                                                                                                                            .addClasses (CSS_CLASS_HELP_CHEVRON,
                                                                                                                                         CBootstrapCSS.MS_AUTO));
    final HCDiv aBody = new HCDiv ().addChild (new HCDiv ().addClass (CBootstrapCSS.MT_2).addChild (aHelpNode));
    BootstrapCollapseHelper.makeCollapsible (aToggle, aBody);

    if (isExtendedHelpEnabled ())
    {
      // Initially expanded
      aBody.addClass (CBootstrapCSS.SHOW);
      aToggle.customAttrs ().setAriaExpanded (true);
    }
    else
    {
      // Initially collapsed
      aToggle.addClass (CBootstrapCSS.COLLAPSED);
    }

    aWPEC.getNodeList ().addChild (new BootstrapInfoBox ().addChild (aToggle).addChild (aBody));
  }
}
