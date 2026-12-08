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

import com.helger.annotation.Nonempty;
import com.helger.photon.bootstrap5.pages.AbstractBootstrapWebPage;
import com.helger.photon.uicore.page.WebPageExecutionContext;

/**
 * Base class for simple pages.
 *
 * @author Philip Helger
 */
public abstract class AbstractSMPWebPage extends AbstractBootstrapWebPage <WebPageExecutionContext>
{
  protected static final String HR_EXT_WARNING = "This SMP is configured to run in HR eDelivery Extension Mode. The Croatian AMS (=SML) does not seem to offer the necessary server interface. So don't wonder if you receive weird error messages.";

  protected AbstractSMPWebPage (@NonNull @Nonempty final String sID, @NonNull final String sName)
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
}
