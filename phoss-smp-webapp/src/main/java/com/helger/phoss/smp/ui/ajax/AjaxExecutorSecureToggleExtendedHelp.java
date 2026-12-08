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
package com.helger.phoss.smp.ui.ajax;

import org.jspecify.annotations.NonNull;

import com.helger.phoss.smp.ui.secure.SecureSessionState;
import com.helger.photon.app.PhotonUnifiedResponse;
import com.helger.photon.core.execcontext.LayoutExecutionContext;

/**
 * Toggle the display of the extended help texts for the current session.
 *
 * @author Philip Helger
 * @since 8.9.0
 */
public final class AjaxExecutorSecureToggleExtendedHelp extends AbstractSMPAjaxExecutor
{
  @Override
  protected void mainHandleRequest (@NonNull final LayoutExecutionContext aLEC,
                                    @NonNull final PhotonUnifiedResponse aAjaxResponse) throws Exception
  {
    final SecureSessionState aSSS = SecureSessionState.getInstance ();
    aSSS.setExtendedHelpEnabled (!aSSS.isExtendedHelpEnabled ());

    aAjaxResponse.jsonEmpty ();
  }
}
