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

import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.base.debug.GlobalDebug;
import com.helger.base.log.LogEscapeHelper;
import com.helger.base.state.EHandled;
import com.helger.base.string.StringHelper;
import com.helger.http.CHttp;
import com.helger.http.CHttpHeader;
import com.helger.http.EHttpMethod;
import com.helger.phoss.smp.config.SMPServerConfiguration;
import com.helger.phoss.smp.exception.SMPBadRequestException;
import com.helger.phoss.smp.exception.SMPInternalErrorException;
import com.helger.phoss.smp.exception.SMPNotFoundException;
import com.helger.phoss.smp.exception.SMPPreconditionFailedException;
import com.helger.phoss.smp.exception.SMPSMLException;
import com.helger.phoss.smp.exception.SMPServerException;
import com.helger.phoss.smp.exception.SMPServiceUnavailableException;
import com.helger.phoss.smp.exception.SMPUnauthorizedException;
import com.helger.phoss.smp.exception.SMPUnknownUserException;
import com.helger.photon.api.AbstractAPIExceptionMapper;
import com.helger.photon.api.InvokableAPIDescriptor;
import com.helger.servlet.response.UnifiedResponse;
import com.helger.web.scope.IRequestWebScopeWithoutResponse;

import jakarta.annotation.Nullable;

/**
 * Special API exception mapper for the SMP REST API.
 *
 * @author Philip Helger
 */
public class SMPRestExceptionMapper extends AbstractAPIExceptionMapper
{
  private static final Logger LOGGER = LoggerFactory.getLogger (SMPRestExceptionMapper.class);

  /** The number of seconds to be used in the "Retry-After" HTTP header */
  private static final int RETRY_AFTER_SECONDS = 60;

  private static void _logRestException (@NonNull final String sMsg, @NonNull final Throwable t)
  {
    _logRestException (sMsg, t, false);
  }

  private static void _logRestException (@NonNull final String sMsg,
                                         @NonNull final Throwable t,
                                         final boolean bForceNoStackTrace)
  {
    final boolean bConfiguredToLog = SMPServerConfiguration.isRestLogExceptions ();
    if (bConfiguredToLog)
    {
      if (bForceNoStackTrace)
        LOGGER.error (SMPRestFilter.LOG_PREFIX +
                      LogEscapeHelper.getEscaped (sMsg) +
                      " - " +
                      LogEscapeHelper.getEscaped (getResponseEntityWithoutStackTrace (t)));
      else
        LOGGER.error (SMPRestFilter.LOG_PREFIX + LogEscapeHelper.getEscaped (sMsg), t);
    }
    else
      LOGGER.error (SMPRestFilter.LOG_PREFIX +
                    LogEscapeHelper.getEscaped (sMsg) +
                    " - " +
                    LogEscapeHelper.getEscaped (getResponseEntityWithoutStackTrace (t)) +
                    " (turn on REST exception logging to see all details)");
  }

  private static void _setSimpleTextResponse (@NonNull final UnifiedResponse aUnifiedResponse,
                                              final int nStatusCode,
                                              @Nullable final String sContent)
  {
    if (SMPServerConfiguration.isRestPayloadOnError ())
    {
      // With payload
      setSimpleTextResponse (aUnifiedResponse, nStatusCode, sContent);
      if (StringHelper.isNotEmpty (sContent))
        aUnifiedResponse.disableCaching ();
    }
    else
    {
      // No payload
      aUnifiedResponse.setStatus (nStatusCode);
    }
  }

  @NonNull
  public EHandled applyExceptionOnResponse (@NonNull final InvokableAPIDescriptor aInvokableDescriptor,
                                            @NonNull final IRequestWebScopeWithoutResponse aRequestScope,
                                            @NonNull final UnifiedResponse aUnifiedResponse,
                                            @NonNull final Throwable aThrowable)
  {
    // From specific to general
    if (aThrowable instanceof SMPUnauthorizedException)
    {
      _logRestException ("Unauthorized", aThrowable);
      _setSimpleTextResponse (aUnifiedResponse, CHttp.HTTP_FORBIDDEN, getResponseEntityWithoutStackTrace (aThrowable));
      return EHandled.HANDLED;
    }
    if (aThrowable instanceof SMPUnknownUserException)
    {
      _logRestException ("Unknown user", aThrowable);
      _setSimpleTextResponse (aUnifiedResponse, CHttp.HTTP_FORBIDDEN, getResponseEntityWithoutStackTrace (aThrowable));
      return EHandled.HANDLED;
    }
    if (aThrowable instanceof SMPSMLException)
    {
      _logRestException ("SMP SML error", aThrowable);
      _setSimpleTextResponse (aUnifiedResponse,
                              CHttp.HTTP_INTERNAL_SERVER_ERROR,
                              GlobalDebug.isDebugMode () ? getResponseEntityWithStackTrace (aThrowable)
                                                         : getResponseEntityWithoutStackTrace (aThrowable));
      return EHandled.HANDLED;
    }
    if (aThrowable instanceof SMPNotFoundException)
    {
      if (aRequestScope.getHttpMethod () == EHttpMethod.DELETE && SMPServerConfiguration.isRestDeleteNotFoundAsOk ())
      {
        _logRestException ("Not found on DELETE (treated as OK)", aThrowable);
        aUnifiedResponse.setStatus (CHttp.HTTP_NO_CONTENT);
      }
      else
      {
        _logRestException ("Not found", aThrowable);
        _setSimpleTextResponse (aUnifiedResponse,
                                CHttp.HTTP_NOT_FOUND,
                                getResponseEntityWithoutStackTrace (aThrowable));
      }
      return EHandled.HANDLED;
    }
    if (aThrowable instanceof SMPInternalErrorException)
    {
      _logRestException ("Internal error", aThrowable);
      _setSimpleTextResponse (aUnifiedResponse,
                              CHttp.HTTP_INTERNAL_SERVER_ERROR,
                              GlobalDebug.isDebugMode () ? getResponseEntityWithStackTrace (aThrowable)
                                                         : getResponseEntityWithoutStackTrace (aThrowable));
      return EHandled.HANDLED;
    }
    if (aThrowable instanceof SMPBadRequestException)
    {
      // Forcing no stack trace, because the context should be self-explanatory
      _logRestException ("Bad request", aThrowable, true);
      _setSimpleTextResponse (aUnifiedResponse,
                              CHttp.HTTP_BAD_REQUEST,
                              getResponseEntityWithoutStackTrace (aThrowable));
      return EHandled.HANDLED;
    }
    if (aThrowable instanceof SMPPreconditionFailedException)
    {
      // Forcing no stack trace, because the context should be self-explanatory
      _logRestException ("Precondition failed", aThrowable, true);
      _setSimpleTextResponse (aUnifiedResponse,
                              CHttp.HTTP_PRECONDITION_FAILED,
                              getResponseEntityWithoutStackTrace (aThrowable));
      return EHandled.HANDLED;
    }
    if (aThrowable instanceof SMPServiceUnavailableException)
    {
      // Forcing no stack trace, because the context should be self-explanatory
      _logRestException ("Service unavailable", aThrowable, true);
      aUnifiedResponse.setCustomResponseHeader (CHttpHeader.RETRY_AFTER, Integer.toString (RETRY_AFTER_SECONDS));
      _setSimpleTextResponse (aUnifiedResponse,
                              CHttp.HTTP_SERVICE_UNAVAILABLE,
                              getResponseEntityWithoutStackTrace (aThrowable));
      return EHandled.HANDLED;
    }
    if (aThrowable instanceof SMPServerException)
    {
      // Generic fallback only
      _logRestException ("Generic SMP error", aThrowable);
      _setSimpleTextResponse (aUnifiedResponse,
                              CHttp.HTTP_INTERNAL_SERVER_ERROR,
                              getResponseEntityWithoutStackTrace (aThrowable));
      return EHandled.HANDLED;
    }
    if (aThrowable instanceof RuntimeException)
    {
      _logRestException ("Runtime exception - " + aThrowable.getClass ().getName (), aThrowable);
      _setSimpleTextResponse (aUnifiedResponse,
                              CHttp.HTTP_INTERNAL_SERVER_ERROR,
                              GlobalDebug.isDebugMode () ? getResponseEntityWithStackTrace (aThrowable)
                                                         : getResponseEntityWithoutStackTrace (aThrowable));
      return EHandled.HANDLED;
    }

    // We don't know that exception
    return EHandled.UNHANDLED;
  }
}
