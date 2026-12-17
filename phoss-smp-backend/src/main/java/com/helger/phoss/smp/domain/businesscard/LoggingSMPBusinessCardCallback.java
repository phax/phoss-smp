/*
 * Copyright (C) 2015-2026 Philip Helger and contributors
 * philip[at]helger[dot]com
 *
 * The Original Code is Copyright The Peppol project (http://www.peppol.eu)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.helger.phoss.smp.domain.businesscard;

import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.base.log.LogEscapeHelper;

/**
 * Logging implementation of {@link ISMPBusinessCardCallback}
 *
 * @author Philip Helger
 * @since 5.2.6
 */
public class LoggingSMPBusinessCardCallback implements ISMPBusinessCardCallback
{
  private static final Logger LOGGER = LoggerFactory.getLogger (LoggingSMPBusinessCardCallback.class);

  public void onSMPBusinessCardCreatedOrUpdated (@NonNull final ISMPBusinessCard aBusinessCard,
                                                 final boolean bSyncToDirectory)
  {
    LOGGER.info ("Successfully Created/Updated BusinessCard with ID '" +
                 LogEscapeHelper.getEscaped (aBusinessCard.getParticipantIdentifier ().getURIEncoded ()) +
                 "'");
  }

  public void onSMPBusinessCardDeleted (@NonNull final ISMPBusinessCard aBusinessCard, final boolean bSyncToDirectory)
  {
    LOGGER.info ("Successfully Deleted BusinessCard with ID '" +
                 LogEscapeHelper.getEscaped (aBusinessCard.getParticipantIdentifier ().getURIEncoded ()) +
                 "'");
  }
}
