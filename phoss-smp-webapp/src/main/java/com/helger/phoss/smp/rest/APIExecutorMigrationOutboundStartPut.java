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
import com.helger.base.log.LogEscapeHelper;
import com.helger.base.string.StringHelper;
import com.helger.peppol.sml.ISMLInfo;
import com.helger.peppol.smlclient.ManageParticipantIdentifierServiceCaller;
import com.helger.peppol.smlclient.participant.BadRequestFault;
import com.helger.peppol.smlclient.participant.InternalErrorFault;
import com.helger.peppol.smlclient.participant.NotFoundFault;
import com.helger.peppol.smlclient.participant.UnauthorizedFault;
import com.helger.peppolid.IParticipantIdentifier;
import com.helger.peppolid.factory.IIdentifierFactory;
import com.helger.phoss.smp.config.SMPServerConfiguration;
import com.helger.phoss.smp.domain.SMPMetaManager;
import com.helger.phoss.smp.domain.pmigration.EParticipantMigrationDirection;
import com.helger.phoss.smp.domain.pmigration.EParticipantMigrationState;
import com.helger.phoss.smp.domain.pmigration.ISMPParticipantMigration;
import com.helger.phoss.smp.domain.pmigration.ISMPParticipantMigrationManager;
import com.helger.phoss.smp.domain.servicegroup.ISMPServiceGroupManager;
import com.helger.phoss.smp.domain.user.SMPUserManagerPhoton;
import com.helger.phoss.smp.exception.SMPBadRequestException;
import com.helger.phoss.smp.exception.SMPInternalErrorException;
import com.helger.phoss.smp.exception.SMPPreconditionFailedException;
import com.helger.phoss.smp.exception.SMPSMLException;
import com.helger.phoss.smp.restapi.ISMPServerAPIDataProvider;
import com.helger.phoss.smp.restapi.SMPAPICredentials;
import com.helger.phoss.smp.settings.ISMPSettings;
import com.helger.phoss.smp.smlhook.SmpSmlHelper;
import com.helger.photon.api.IAPIDescriptor;
import com.helger.photon.app.PhotonUnifiedResponse;
import com.helger.web.scope.IRequestWebScopeWithoutResponse;
import com.helger.xml.microdom.IMicroDocument;
import com.helger.xml.microdom.IMicroElement;
import com.helger.xml.microdom.MicroDocument;
import com.sun.xml.ws.client.ClientTransportException;

/**
 * REST API to start an outbound migration for a participant
 *
 * @author Philip Helger
 * @since 5.6.0
 */
public final class APIExecutorMigrationOutboundStartPut extends AbstractSMPAPIExecutor
{
  public static final String XML_ELEMENT_PARTICIPANT_ID = "participantID";
  public static final String XML_ELEMENT_MIGRATION_KEY = "migrationKey";
  /** Query parameter to explicitly replace the migration key of a migration in progress */
  public static final String PARAM_RENEW = "renew";
  private static final Logger LOGGER = LoggerFactory.getLogger (APIExecutorMigrationOutboundStartPut.class);

  @Override
  protected void invokeAPI (@NonNull final IAPIDescriptor aAPIDescriptor,
                            @NonNull @Nonempty final String sPath,
                            @NonNull final Map <String, String> aPathVariables,
                            @NonNull final IRequestWebScopeWithoutResponse aRequestScope,
                            @NonNull final PhotonUnifiedResponse aUnifiedResponse) throws Exception
  {
    final String sPathServiceGroupID = StringHelper.trim (aPathVariables.get (SMPRestFilter.PARAM_SERVICE_GROUP_ID));
    final ISMPServerAPIDataProvider aDataProvider = new SMPRestDataProvider (aRequestScope);

    // Is the writable API disabled?
    if (SMPMetaManager.getSettings ().isRESTWritableAPIDisabled ())
    {
      throw new SMPPreconditionFailedException ("The writable REST API is disabled. migrationOutboundStart will not be executed",
                                                aDataProvider.getCurrentURI ());
    }

    final String sLogPrefix = "[REST API Migration-Outbound-Start] ";
    LOGGER.info (sLogPrefix +
                 "Starting outbound migration for Service Group ID '" +
                 LogEscapeHelper.getEscaped (sPathServiceGroupID) +
                 "'");

    // Only authenticated user may do so
    final SMPAPICredentials aCredentials = getMandatoryAuth (aRequestScope.headers ());
    SMPUserManagerPhoton.validateUserCredentials (aCredentials);

    final ISMPSettings aSettings = SMPMetaManager.getSettings ();
    final ISMLInfo aSMLInfo = aSettings.getSMLInfo ();
    final IIdentifierFactory aIdentifierFactory = SMPMetaManager.getIdentifierFactory ();
    final ISMPServiceGroupManager aServiceGroupMgr = SMPMetaManager.getServiceGroupMgr ();
    final ISMPParticipantMigrationManager aParticipantMigrationMgr = SMPMetaManager.getParticipantMigrationMgr ();

    if (aSMLInfo == null)
    {
      throw new SMPPreconditionFailedException ("Currently no SML is available. Please select it in the UI at the 'SMP Settings' page",
                                                aDataProvider.getCurrentURI ());
    }
    if (!aSettings.isSMLEnabled ())
    {
      throw new SMPPreconditionFailedException ("SML Connection is not enabled hence no participant can be migrated",
                                                aDataProvider.getCurrentURI ());
    }

    final IParticipantIdentifier aServiceGroupID = aIdentifierFactory.parseParticipantIdentifier (sPathServiceGroupID);
    if (aServiceGroupID == null)
    {
      // Invalid identifier
      throw SMPBadRequestException.failedToParseSG (sPathServiceGroupID, aDataProvider.getCurrentURI ());
    }

    // Check that service group exists
    if (!aServiceGroupMgr.containsSMPServiceGroupWithID (aServiceGroupID))
    {
      throw new SMPBadRequestException ("The Service Group '" + sPathServiceGroupID + "' does not exist",
                                        aDataProvider.getCurrentURI ());
    }

    // Ensure no existing migration is in process, except a new key was explicitly requested
    final boolean bRenew = aRequestScope.params ().getAsBoolean (PARAM_RENEW, false);
    final ISMPParticipantMigration aExistingMigration = aParticipantMigrationMgr.getParticipantMigrationOfParticipantID (EParticipantMigrationDirection.OUTBOUND,
                                                                                                                         EParticipantMigrationState.IN_PROGRESS,
                                                                                                                         aServiceGroupID);
    if (aExistingMigration != null && !bRenew)
    {
      throw new SMPBadRequestException ("The outbound Participant Migration of the Service Group '" +
                                        sPathServiceGroupID +
                                        "' is already in progress. Use the query parameter '" +
                                        PARAM_RENEW +
                                        "=true' to create a new migration key and invalidate the existing one.",
                                        aDataProvider.getCurrentURI ());
    }

    String sMigrationKey = null;
    try
    {
      final ManageParticipantIdentifierServiceCaller aCaller = SmpSmlHelper.createSMLCallerPI (aSMLInfo);

      // Create a random migration key,
      // Than call SML
      sMigrationKey = aCaller.prepareToMigrate (aServiceGroupID, SMPServerConfiguration.getSMLSMPID ());
      LOGGER.info (sLogPrefix +
                   "Successfully called prepareToMigrate on SML. Created migration key is '" +
                   LogEscapeHelper.getEscaped (sMigrationKey) +
                   "'");
    }
    catch (final BadRequestFault | InternalErrorFault | NotFoundFault | UnauthorizedFault | ClientTransportException ex)
    {
      throw new SMPSMLException ("Failed to call prepareToMigrate on SML for Service Group '" +
                                 sPathServiceGroupID +
                                 "'",
                                 ex);
    }

    // The SML replaced the old key, so the old record is obsolete
    if (aExistingMigration != null)
    {
      aParticipantMigrationMgr.deleteParticipantMigrationOfID (aExistingMigration.getID ());
      LOGGER.info (sLogPrefix +
                   "Replaced the migration key of the outbound Participant Migration with ID '" +
                   aExistingMigration.getID () +
                   "'");
    }

    // Remember internally
    final ISMPParticipantMigration aMigration = aParticipantMigrationMgr.createOutboundParticipantMigration (aServiceGroupID,
                                                                                                             sMigrationKey);
    if (aMigration == null)
    {
      throw new SMPInternalErrorException ("Failed to create outbound Participant Migration for '" +
                                           sPathServiceGroupID +
                                           "' internally");
    }

    LOGGER.info (sLogPrefix +
                 "Successfully created outbound Participant Migration with ID '" +
                 aMigration.getID () +
                 "' internally.");

    // Build result
    final IMicroDocument aResponseDoc = new MicroDocument ();
    final IMicroElement eRoot = aResponseDoc.addElement ("migrationOutboundResponse");
    eRoot.setAttribute ("success", true);
    eRoot.addElement (XML_ELEMENT_PARTICIPANT_ID).addText (sPathServiceGroupID);
    eRoot.addElement (XML_ELEMENT_MIGRATION_KEY).addText (sMigrationKey);

    aUnifiedResponse.xml (aResponseDoc);
  }
}
