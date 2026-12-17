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
package com.helger.phoss.smp.domain.serviceinfo;

import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.base.log.LogEscapeHelper;

/**
 * Logging implementation of {@link ISMPServiceInformationCallback}
 *
 * @author Philip Helger
 */
public class LoggingSMPServiceInformationCallback implements ISMPServiceInformationCallback
{
  private static final Logger LOGGER = LoggerFactory.getLogger (LoggingSMPServiceInformationCallback.class);

  @Override
  public void onSMPServiceInformationCreated (@NonNull final ISMPServiceInformation aServiceInformation)
  {
    LOGGER.info ("Successfully Created ServiceInformation at '" +
                 LogEscapeHelper.getEscaped (aServiceInformation.getServiceGroupID ()) +
                 "' for " +
                 LogEscapeHelper.getEscaped (aServiceInformation.getDocumentTypeIdentifier ().getURIEncoded ()));
  }

  @Override
  public void onSMPServiceInformationUpdated (@NonNull final ISMPServiceInformation aServiceInformation)
  {
    LOGGER.info ("Successfully Updated ServiceInformation at '" +
                 LogEscapeHelper.getEscaped (aServiceInformation.getServiceGroupID ()) +
                 "' for " +
                 LogEscapeHelper.getEscaped (aServiceInformation.getDocumentTypeIdentifier ().getURIEncoded ()));
  }

  @Override
  public void onSMPServiceInformationDeleted (@NonNull final ISMPServiceInformation aServiceInformation)
  {
    LOGGER.info ("Successfully Deleted ServiceInformation at '" +
                 LogEscapeHelper.getEscaped (aServiceInformation.getServiceGroupID ()) +
                 "' for " +
                 LogEscapeHelper.getEscaped (aServiceInformation.getDocumentTypeIdentifier ().getURIEncoded ()));
  }
}
