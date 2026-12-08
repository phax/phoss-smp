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

import java.util.Locale;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.Nonempty;
import com.helger.base.id.IHasID;
import com.helger.base.string.StringHelper;
import com.helger.diagnostics.error.IError;
import com.helger.html.hc.impl.HCNodeList;
import com.helger.phoss.smp.ui.secure.hc.HCButtonToolbarSticky;
import com.helger.photon.bootstrap5.alert.BootstrapBox;
import com.helger.photon.bootstrap5.alert.EBootstrapAlertType;
import com.helger.photon.bootstrap5.buttongroup.BootstrapButtonToolbar;
import com.helger.photon.bootstrap5.grid.BootstrapGridSpec;
import com.helger.photon.bootstrap5.pages.AbstractBootstrapWebPageForm;
import com.helger.photon.core.form.FormErrorList;
import com.helger.photon.uicore.page.WebPageExecutionContext;

/**
 * Base class for form based pages
 *
 * @author Philip Helger
 * @param <DATATYPE>
 *        The handled data type.
 */
public abstract class AbstractSMPWebPageForm <DATATYPE extends IHasID <String>> extends
                                             AbstractBootstrapWebPageForm <DATATYPE, WebPageExecutionContext>
{
  /** Grid spec for identifier schemes */
  protected static final BootstrapGridSpec GS_IDENTIFIER_SCHEME = BootstrapGridSpec.builder ()
                                                                                   .xs (6)
                                                                                   .lg (4)
                                                                                   .xl (3)
                                                                                   .build ();
  /** Grid spec for identifier values */
  protected static final BootstrapGridSpec GS_IDENTIFIER_VALUE = GS_IDENTIFIER_SCHEME.getInverse ();

  protected static final String HR_EXT_WARNING = AbstractSMPWebPage.HR_EXT_WARNING;

  protected AbstractSMPWebPageForm (@NonNull @Nonempty final String sID, @NonNull final String sName)
  {
    super (sID, sName);
  }

  @Override
  protected void beforeFillContent (@NonNull final WebPageExecutionContext aWPEC)
  {
    super.beforeFillContent (aWPEC);

    // Add the help text of this page (if any)
    SMPHelpUI.addPageHelp (aWPEC, getID ());
  }

  @Override
  protected void onInputFormError (@NonNull final WebPageExecutionContext aWPEC,
                                   @NonNull final FormErrorList aFormErrors)
  {
    final HCNodeList aNodeList = aWPEC.getNodeList ();
    final Locale aDisplayLocale = aWPEC.getDisplayLocale ();

    // Show all global errors that don't have a specific error field
    for (final IError aError : aFormErrors)
      if (StringHelper.isEmpty (aError.getErrorFieldName ()))
      {
        final EBootstrapAlertType eType = aError.isError () ? EBootstrapAlertType.DANGER : EBootstrapAlertType.WARNING;
        aNodeList.addChild (new BootstrapBox (eType).addChild (aError.getAsString (aDisplayLocale)));
      }
  }

  @Override
  @NonNull
  protected BootstrapButtonToolbar createNewCreateToolbar (@NonNull final WebPageExecutionContext aWPEC)
  {
    return new HCButtonToolbarSticky (aWPEC);
  }

  @Override
  @NonNull
  protected BootstrapButtonToolbar createNewEditToolbar (@NonNull final WebPageExecutionContext aWPEC)
  {
    return new HCButtonToolbarSticky (aWPEC);
  }

  @Override
  @NonNull
  protected BootstrapButtonToolbar createNewViewToolbar (@NonNull final WebPageExecutionContext aWPEC)
  {
    return new HCButtonToolbarSticky (aWPEC);
  }
}
