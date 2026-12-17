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

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Locale;

import org.junit.Test;

import com.helger.collection.commons.CommonsHashSet;
import com.helger.collection.commons.ICommonsSet;
import com.helger.html.hc.IHCNode;
import com.helger.phoss.smp.ui.secure.CMenuSecure;
import com.helger.photon.bootstrap5.pages.BootstrapPagesMenuConfigurator;
import com.helger.photon.uicore.page.help.IWebPageHelpProvider;
import com.helger.photon.uicore.page.help.MarkdownClassPathWebPageHelpProvider;

/**
 * Test class for class {@link SMPHelpUI}.
 *
 * @author Philip Helger
 */
public final class SMPHelpUITest
{
  @Test
  public void testUnknownPage ()
  {
    final MarkdownClassPathWebPageHelpProvider aProvider = SMPHelpUI.getHelpProvider ();
    assertNull (aProvider.getHelpText ("does-not-exist", Locale.ENGLISH));
    assertNull (aProvider.getHelpContent ("does-not-exist", Locale.ENGLISH));
  }

  @Test
  public void testAllHelpProvider ()
  {
    final IWebPageHelpProvider aProvider = SMPHelpUI.getAllHelpProvider ();
    // SMP page
    assertNotNull (aProvider.getHelpContent (CMenuSecure.MENU_SMP_SETTINGS, Locale.ENGLISH));
    // ph-oton-bootstrap5 admin page
    assertNotNull (aProvider.getHelpContent (BootstrapPagesMenuConfigurator.MENU_ADMIN_SECURITY_USER, Locale.ENGLISH));
    assertNull (aProvider.getHelpContent ("does-not-exist", Locale.ENGLISH));
  }

  @Test
  public void testAllHelpFiles () throws Exception
  {
    // All menu item IDs of the secure area, including the ph-oton-bootstrap5 admin pages, whose help
    // texts may be overridden
    final ICommonsSet <String> aMenuIDs = new CommonsHashSet <> ();
    for (final Class <?> aClass : new Class <?> [] { CMenuSecure.class, BootstrapPagesMenuConfigurator.class })
      for (final Field aField : aClass.getDeclaredFields ())
        if (Modifier.isStatic (aField.getModifiers ()) && aField.getType () == String.class)
          aMenuIDs.add ((String) aField.get (null));

    final MarkdownClassPathWebPageHelpProvider aProvider = SMPHelpUI.getHelpProvider ();
    final File [] aFiles = new File ("src/main/resources/smp/help/en").listFiles ( (d, n) -> n.endsWith (".md"));
    assertNotNull (aFiles);
    assertTrue (aFiles.length > 0);
    for (final File aFile : aFiles)
    {
      final String sPageID = aFile.getName ().substring (0, aFile.getName ().length () - 3);
      assertTrue ("Help file for unknown page '" + sPageID + "'", aMenuIDs.contains (sPageID));

      // Placeholders must be resolved
      final String sText = aProvider.getHelpText (sPageID, Locale.ENGLISH);
      assertNotNull (sText);
      assertFalse (sText, sText.contains ("${"));

      // Fallback to English
      assertNotNull (aProvider.getHelpText (sPageID, Locale.GERMAN));

      final IHCNode aNode = aProvider.getHelpContent (sPageID, Locale.ENGLISH);
      assertNotNull (aNode);
      assertTrue (aNode.hasChildren ());
    }
  }
}
