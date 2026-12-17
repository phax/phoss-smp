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
package com.helger.phoss.smp.rest;

import java.util.Map;

import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.Nonempty;
import com.helger.base.io.nonblocking.NonBlockingByteArrayOutputStream;
import com.helger.base.log.LogEscapeHelper;
import com.helger.base.string.StringHelper;
import com.helger.collection.commons.ICommonsList;
import com.helger.phoss.smp.domain.SMPMetaManager;
import com.helger.phoss.smp.domain.servicegroup.ISMPServiceGroup;
import com.helger.phoss.smp.domain.servicegroup.ISMPServiceGroupManager;
import com.helger.phoss.smp.domain.user.SMPUserManagerPhoton;
import com.helger.phoss.smp.exception.SMPServiceUnavailableException;
import com.helger.phoss.smp.exception.SMPUnauthorizedException;
import com.helger.phoss.smp.exchange.ServiceGroupExport;
import com.helger.phoss.smp.exchange.ServiceGroupExportJob;
import com.helger.phoss.smp.restapi.ISMPServerAPIDataProvider;
import com.helger.phoss.smp.restapi.SMPAPICredentials;
import com.helger.phoss.smp.settings.ISMPSettings;
import com.helger.photon.api.IAPIDescriptor;
import com.helger.photon.app.PhotonUnifiedResponse;
import com.helger.photon.security.user.IUser;
import com.helger.web.scope.IRequestWebScopeWithoutResponse;

/**
 * REST API to export all Service Groups of one owner into XML v1
 *
 * @author Philip Helger
 * @since 5.6.0
 */
public final class APIExecutorExportByOwnerXMLVer1 extends AbstractSMPAPIExecutor
{
  public static final String PARAM_INCLUDE_BUSINESS_CARDS = "include-business-cards";

  private static final Logger LOGGER = LoggerFactory.getLogger (APIExecutorExportByOwnerXMLVer1.class);

  @Override
  protected void invokeAPI (@NonNull final IAPIDescriptor aAPIDescriptor,
                            @NonNull @Nonempty final String sPath,
                            @NonNull final Map <String, String> aPathVariables,
                            @NonNull final IRequestWebScopeWithoutResponse aRequestScope,
                            @NonNull final PhotonUnifiedResponse aUnifiedResponse) throws Exception
  {
    final String sLogPrefix = "[REST API Export-ByOwner-XML-V1] ";
    final String sPathUserLoginName = StringHelper.trim (aPathVariables.get (SMPRestFilter.PARAM_USER_ID));
    LOGGER.info (sLogPrefix +
                 "Starting Export for all of owner '" +
                 LogEscapeHelper.getEscaped (sPathUserLoginName) +
                 "'");

    // Only authenticated user may do so
    final SMPAPICredentials aCredentials = getMandatoryAuth (aRequestScope.headers ());
    final IUser aUser = SMPUserManagerPhoton.validateUserCredentials (aCredentials);

    // Start action after authentication
    final ISMPSettings aSettings = SMPMetaManager.getSettings ();
    final ISMPServiceGroupManager aServiceGroupMgr = SMPMetaManager.getServiceGroupMgr ();
    final ISMPServerAPIDataProvider aDataProvider = new SMPRestDataProvider (aRequestScope);
    if (!aUser.getLoginName ().equals (sPathUserLoginName))
    {
      throw new SMPUnauthorizedException ("URL user '" +
                                          sPathUserLoginName +
                                          "' does not match HTTP Basic Auth user name '" +
                                          aUser.getLoginName () +
                                          "'",
                                          aDataProvider.getCurrentURI ());
    }
    // Only a single export may run at a time, because a single owner may own all Service Groups
    if (!ServiceGroupExportJob.LOCK.tryAcquire (aUser.getID ()))
    {
      throw new SMPServiceUnavailableException ("Another Service Group export is already running. Please try again later",
                                                aDataProvider.getCurrentURI ());
    }

    try
    {
      // Now get all relevant service groups
      final ICommonsList <ISMPServiceGroup> aAllServiceGroups = aServiceGroupMgr.getAllSMPServiceGroupsOfOwner (aUser.getID ());

      final boolean bIncludeBusinessCards = aRequestScope.params ()
                                                         .getAsBoolean (PARAM_INCLUDE_BUSINESS_CARDS,
                                                                        aSettings.isDirectoryIntegrationEnabled ());

      // Stream the export, so that never more than a single Service Group is kept in memory
      try (final NonBlockingByteArrayOutputStream aBAOS = new NonBlockingByteArrayOutputStream ())
      {
        ServiceGroupExport.createExportDataXMLVer10 (aAllServiceGroups, bIncludeBusinessCards, aBAOS);

        LOGGER.info (sLogPrefix + "Finished creating Export data");

        // Build the XML response
        aUnifiedResponse.setContent (aBAOS);
        aUnifiedResponse.setCharset (ServiceGroupExport.XML_WRITER_SETTINGS.getCharset ());
        aUnifiedResponse.setMimeType (ServiceGroupExport.getExportMimeType ());
      }
    }
    finally
    {
      ServiceGroupExportJob.LOCK.release ();
    }
  }
}
