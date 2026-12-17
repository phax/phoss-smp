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
package com.helger.phoss.smp.smlhook;

import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.base.log.LogEscapeHelper;
import com.helger.peppol.sml.ISMLInfo;
import com.helger.peppol.smlclient.ManageParticipantIdentifierServiceCaller;
import com.helger.peppol.smlclient.participant.NotFoundFault;
import com.helger.peppol.smlclient.participant.UnauthorizedFault;
import com.helger.peppolid.IParticipantIdentifier;
import com.helger.peppolid.simple.participant.SimpleParticipantIdentifier;
import com.helger.phoss.smp.config.SMPServerConfiguration;
import com.helger.phoss.smp.domain.SMPMetaManager;

/**
 * An implementation of the RegistrationHook that informs the SML of updates to this SMP's
 * identifiers.<br>
 * The design of this hook is very bogus! It relies on the postUpdate always being called in order
 * in this Thread.
 *
 * @author PEPPOL.AT, BRZ, Philip Helger
 */
@NotThreadSafe
public class RegistrationHookWriteToSML implements IRegistrationHook
{
  private static final Logger LOGGER = LoggerFactory.getLogger (RegistrationHookWriteToSML.class);

  // SMP ID is static and cannot change
  private static final String SMP_ID = SMPServerConfiguration.getSMLSMPID ();

  public RegistrationHookWriteToSML ()
  {}

  @NonNull
  private static ManageParticipantIdentifierServiceCaller _createSMLCaller ()
  {
    // SML endpoint (incl. the service name)
    final ISMLInfo aSMLInfo = SMPMetaManager.getSettings ().getSMLInfo ();
    if (aSMLInfo == null)
      throw new IllegalStateException ("Failed to get SML manage participant endpoint URL");

    return SmpSmlHelper.createSMLCallerPI (aSMLInfo);
  }

  public void createServiceGroup (@NonNull final IParticipantIdentifier aBusinessIdentifier) throws RegistrationHookException
  {
    final String sParticipantID = aBusinessIdentifier.getURIEncoded ();

    LOGGER.info ("Trying to CREATE business " +
                 LogEscapeHelper.getEscaped (sParticipantID) +
                 " for " +
                 SMP_ID +
                 " in SML");
    try
    {
      // Explicit constructor call is needed here!
      _createSMLCaller ().create (SMP_ID, new SimpleParticipantIdentifier (aBusinessIdentifier));

      LOGGER.info ("Succeeded in CREATE business " + LogEscapeHelper.getEscaped (sParticipantID) + " in SML");
    }
    catch (final UnauthorizedFault ex)
    {
      final String sMsg = "Seems like this SMP is not registered to the SML, or you're providing invalid credentials!";
      throw new RegistrationHookException (sMsg, ex);
    }
    catch (final Exception ex)
    {
      final String sMsg = "Could not create business " + sParticipantID + " in SML";
      throw new RegistrationHookException (sMsg, ex);
    }
  }

  public void undoCreateServiceGroup (@NonNull final IParticipantIdentifier aBusinessIdentifier) throws RegistrationHookException
  {
    final String sParticipantID = aBusinessIdentifier.getURIEncoded ();
    LOGGER.warn ("CREATE failed in SMP backend, so deleting again business " +
                 LogEscapeHelper.getEscaped (sParticipantID) +
                 " for " +
                 SMP_ID +
                 " from SML.");
    try
    {
      // Undo create
      // Explicit constructor call is needed here!
      _createSMLCaller ().delete (SMP_ID, new SimpleParticipantIdentifier (aBusinessIdentifier));
      LOGGER.warn ("Succeeded in deleting again business " +
                   LogEscapeHelper.getEscaped (sParticipantID) +
                   " from SML.");
    }
    catch (final Exception ex)
    {
      final String sMsg = "Unable to rollback create business " + sParticipantID + " in SML";
      throw new RegistrationHookException (sMsg, ex);
    }
  }

  public void deleteServiceGroup (@NonNull final IParticipantIdentifier aBusinessIdentifier) throws RegistrationHookException
  {
    final String sParticipantID = aBusinessIdentifier.getURIEncoded ();

    LOGGER.info ("Trying to DELETE business " +
                 LogEscapeHelper.getEscaped (sParticipantID) +
                 " for " +
                 SMP_ID +
                 " from SML");
    try
    {
      // Use the version with the SMP ID to be on the safe side
      // Explicit constructor call is needed here!
      _createSMLCaller ().delete (SMP_ID, new SimpleParticipantIdentifier (aBusinessIdentifier));

      LOGGER.info ("Succeeded in deleting business " + LogEscapeHelper.getEscaped (sParticipantID) + " from SML");
    }
    catch (final NotFoundFault ex)
    {
      final String sMsg = "The business " +
                          sParticipantID +
                          " was not present in the SML and hence could not be deleted.";
      throw new RegistrationHookException (sMsg, ex);
    }
    catch (final Exception ex)
    {
      final String sMsg = "Could not delete business " + sParticipantID + " from SML.";
      throw new RegistrationHookException (sMsg, ex);
    }
  }

  public void undoDeleteServiceGroup (@NonNull final IParticipantIdentifier aBusinessIdentifier) throws RegistrationHookException
  {
    final String sParticipantID = aBusinessIdentifier.getURIEncoded ();
    LOGGER.warn ("DELETE failed in SMP backend, so creating again business " +
                 LogEscapeHelper.getEscaped (sParticipantID) +
                 " for " +
                 SMP_ID +
                 " in SML.");
    try
    {
      // Undo delete
      // Explicit constructor call is needed here!
      _createSMLCaller ().create (SMP_ID, new SimpleParticipantIdentifier (aBusinessIdentifier));
      LOGGER.warn ("Succeeded in creating again business " + LogEscapeHelper.getEscaped (sParticipantID) + " in SML.");
    }
    catch (final Exception ex)
    {
      final String sMsg = "Unable to rollback delete business " + sParticipantID + " in SML";
      throw new RegistrationHookException (sMsg, ex);
    }
  }
}
