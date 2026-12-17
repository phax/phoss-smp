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
/**
smpquery/iso6523-actori * Copyright (C) 2014-2020 Philip Helger and contributors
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

import java.io.IOException;

import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.base.log.LogEscapeHelper;
import com.helger.base.state.EContinue;
import com.helger.cache.regex.RegExHelper;
import com.helger.http.CHttp;
import com.helger.http.EHttpMethod;
import com.helger.http.EHttpVersion;
import com.helger.mime.CMimeType;
import com.helger.phoss.smp.config.SMPServerConfiguration;
import com.helger.phoss.smp.domain.pmigration.EParticipantMigrationDirection;
import com.helger.photon.api.APIDescriptor;
import com.helger.photon.api.APIPath;
import com.helger.photon.api.GlobalAPIInvoker;
import com.helger.photon.api.IAPIExceptionMapper;
import com.helger.photon.api.IAPIRegistry;
import com.helger.photon.api.InvokableAPIDescriptor;
import com.helger.photon.app.PhotonUnifiedResponse;
import com.helger.servlet.response.UnifiedResponse;
import com.helger.web.scope.IRequestWebScope;
import com.helger.web.scope.IRequestWebScopeWithoutResponse;
import com.helger.xservlet.AbstractXFilterUnifiedResponse;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;

/**
 * This is the SMP REST filter that MUST be implemented as a filter on "/*"
 *
 * @author Philip Helger
 */
public class SMPRestFilter extends AbstractXFilterUnifiedResponse
{
  public static final String PATH_BUSINESSCARD = "/businesscard/";
  public static final String PATH_COMPLETE = "/complete";
  public static final String PATH_CUSTOM_PROPERTIES = "/customproperties";
  public static final String PATH_ENDPOINTS = "/endpoints";
  public static final String PATH_LIST = "/list";
  public static final String PATH_SERVICE_GROUP_IDS = "/servicegroupids";
  public static final String PATH_SERVICES = "/services";

  public static final String PATH_PREFIX_OASIS_BDXR_SMP_2 = "bdxr-smp-2";
  public static final String PARAM_SERVICE_GROUP_ID = "ServiceGroupId";
  public static final String PARAM_USER_ID = "UserId";
  public static final String PARAM_DOCUMENT_TYPE_ID = "DocumentTypeId";
  public static final String PARAM_PROCESS_ID = "ProcessId";
  public static final String PARAM_MIGRATION_ID = "MigrationId";
  public static final String PARAM_MIGRATION_KEY = "MigrationKey";
  public static final String PARAM_CUSTOM_PROPERTY_NAME = "PropertyName";
  public static final String PARAM_CUSTOM_PROPERTY_TYPE = "PropertyType";

  static final String LOG_PREFIX = "[REST API] ";

  private static final Logger LOGGER = LoggerFactory.getLogger (SMPRestFilter.class);

  /** Application internal paths, that are not served in read-only mode */
  private static final String REGEX_READ_ONLY_BLOCKED_INTERNAL_PATHS = "^/(ajax|logout|secure)(/.*)?$";
  /** Generic ph-oton servlet paths, that are not served in read-only mode, if no API matches */
  private static final String REGEX_READ_ONLY_BLOCKED_SERVLET_PATHS = "^/(api|go|user|userupload)(/.*)?$";

  private final boolean m_bReadOnly;

  public SMPRestFilter ()
  {
    final IAPIExceptionMapper aExceptionMapper = new SMPRestExceptionMapper ();
    final IAPIRegistry aAPIRegistry = GlobalAPIInvoker.getInstance ().getRegistry ();

    final String sQueryPathPrefix = SMPServerConfiguration.getRESTType ().getQueryPathPrefix ();

    // In read-only mode only the public read APIs are registered. The configuration is used directly,
    // so that this also works if the filter is instantiated before the context listener ran.
    m_bReadOnly = SMPServerConfiguration.isReadOnly ();
    final boolean bWritable = !m_bReadOnly;
    // HEAD is only answered, if HTTP caching headers are enabled (since 8.9.0)
    final boolean bHttpCaching = SMPRestHttpCacheHelper.isAnyHttpCachingEnabled ();

    // BusinessCard
    {
      final APIDescriptor aGetBusinessCard = new APIDescriptor (APIPath.get (PATH_BUSINESSCARD +
                                                                             "{" +
                                                                             PARAM_SERVICE_GROUP_ID +
                                                                             "}"), new APIExecutorBusinessCardGet ());
      aGetBusinessCard.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aGetBusinessCard);
    }
    if (bWritable)
    {
      final APIDescriptor aPutBusinessCard = new APIDescriptor (APIPath.put (PATH_BUSINESSCARD +
                                                                             "{" +
                                                                             PARAM_SERVICE_GROUP_ID +
                                                                             "}"), new APIExecutorBusinessCardPut ());
      aPutBusinessCard.allowedMimeTypes ()
                      .addAll (CMimeType.TEXT_XML.getAsString (), CMimeType.APPLICATION_XML.getAsString ());
      aPutBusinessCard.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aPutBusinessCard);
    }
    if (bWritable)
    {
      final APIDescriptor aDeleteBusinessCard = new APIDescriptor (APIPath.delete (PATH_BUSINESSCARD +
                                                                                   "{" +
                                                                                   PARAM_SERVICE_GROUP_ID +
                                                                                   "}"),
                                                                   new APIExecutorBusinessCardDelete ());
      aDeleteBusinessCard.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aDeleteBusinessCard);
    }
    if (bWritable)
    {
      final APIDescriptor aPushBusinessCard = new APIDescriptor (APIPath.post (PATH_BUSINESSCARD +
                                                                               "{" +
                                                                               PARAM_SERVICE_GROUP_ID +
                                                                               "}/push"),
                                                                 new APIExecutorBusinessCardPush ());
      aPushBusinessCard.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aPushBusinessCard);
    }

    // CompleteServiceGroup
    {
      final APIDescriptor aGetCompleteServiceGroup = new APIDescriptor (APIPath.get (PATH_COMPLETE +
                                                                                     "/{" +
                                                                                     PARAM_SERVICE_GROUP_ID +
                                                                                     "}"),
                                                                        new APIExecutorServiceGroupCompleteGet ());
      aGetCompleteServiceGroup.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aGetCompleteServiceGroup);
    }

    // List
    if (bWritable)
    {
      final APIDescriptor aGetList = new APIDescriptor (APIPath.get (PATH_LIST + "/{" + PARAM_USER_ID + "}"),
                                                        new APIExecutorUserListGet ());
      aGetList.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aGetList);
    }

    // Service Group IDs
    if (bWritable)
    {
      final APIDescriptor aGetServiceGroupIDs = new APIDescriptor (APIPath.get (PATH_SERVICE_GROUP_IDS + "/all"),
                                                                   new APIExecutorServiceGroupIDsGet ());
      aGetServiceGroupIDs.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aGetServiceGroupIDs);
    }

    // ServiceGroup
    {
      final APIDescriptor aGetServiceGroup = new APIDescriptor (APIPath.get (sQueryPathPrefix +
                                                                             "/{" +
                                                                             PARAM_SERVICE_GROUP_ID +
                                                                             "}"), new APIExecutorServiceGroupGet ());
      aGetServiceGroup.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aGetServiceGroup);
    }
    if (bHttpCaching)
    {
      final APIDescriptor aHeadServiceGroup = new APIDescriptor (new APIPath (EHttpMethod.HEAD,
                                                                              sQueryPathPrefix +
                                                                                                "/{" +
                                                                                                PARAM_SERVICE_GROUP_ID +
                                                                                                "}"),
                                                                 new APIExecutorServiceGroupHead ());
      aHeadServiceGroup.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aHeadServiceGroup);
    }
    if (bWritable)
    {
      final APIDescriptor aPutServiceGroup = new APIDescriptor (APIPath.put ("/{" + PARAM_SERVICE_GROUP_ID + "}"),
                                                                new APIExecutorServiceGroupPut ());
      aPutServiceGroup.allowedMimeTypes ()
                      .addAll (CMimeType.TEXT_XML.getAsString (), CMimeType.APPLICATION_XML.getAsString ());
      aPutServiceGroup.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aPutServiceGroup);
    }
    if (bWritable)
    {
      final APIDescriptor aDeleteServiceGroup = new APIDescriptor (APIPath.delete ("/{" + PARAM_SERVICE_GROUP_ID + "}"),
                                                                   new APIExecutorServiceGroupDelete ());
      aDeleteServiceGroup.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aDeleteServiceGroup);
    }
    // ServiceMetadata
    {
      final APIDescriptor aGetServiceMetadata = new APIDescriptor (APIPath.get (sQueryPathPrefix +
                                                                                "/{" +
                                                                                PARAM_SERVICE_GROUP_ID +
                                                                                "}" +
                                                                                PATH_SERVICES +
                                                                                "/{" +
                                                                                PARAM_DOCUMENT_TYPE_ID +
                                                                                "}"),
                                                                   new APIExecutorServiceMetadataGet ());
      aGetServiceMetadata.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aGetServiceMetadata);
    }
    if (bHttpCaching)
    {
      final APIDescriptor aHeadServiceMetadata = new APIDescriptor (new APIPath (EHttpMethod.HEAD,
                                                                                 sQueryPathPrefix +
                                                                                                   "/{" +
                                                                                                   PARAM_SERVICE_GROUP_ID +
                                                                                                   "}" +
                                                                                                   PATH_SERVICES +
                                                                                                   "/{" +
                                                                                                   PARAM_DOCUMENT_TYPE_ID +
                                                                                                   "}"),
                                                                    new APIExecutorServiceMetadataHead ());
      aHeadServiceMetadata.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aHeadServiceMetadata);
    }
    if (bWritable)
    {
      final APIDescriptor aPutServiceMetadata = new APIDescriptor (APIPath.put ("/{" +
                                                                                PARAM_SERVICE_GROUP_ID +
                                                                                "}" +
                                                                                PATH_SERVICES +
                                                                                "/{" +
                                                                                PARAM_DOCUMENT_TYPE_ID +
                                                                                "}"),
                                                                   new APIExecutorServiceMetadataPut ());
      aPutServiceMetadata.allowedMimeTypes ()
                         .addAll (CMimeType.TEXT_XML.getAsString (), CMimeType.APPLICATION_XML.getAsString ());
      aPutServiceMetadata.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aPutServiceMetadata);
    }
    if (bWritable)
    {
      final APIDescriptor aDeleteServiceMetadata = new APIDescriptor (APIPath.delete ("/{" +
                                                                                      PARAM_SERVICE_GROUP_ID +
                                                                                      "}" +
                                                                                      PATH_SERVICES +
                                                                                      "/{" +
                                                                                      PARAM_DOCUMENT_TYPE_ID +
                                                                                      "}"),
                                                                      new APIExecutorServiceMetadataDelete ());
      aDeleteServiceMetadata.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aDeleteServiceMetadata);
    }
    if (bWritable)
    {
      final APIDescriptor aDeleteAllServiceMetadata = new APIDescriptor (APIPath.delete ("/{" +
                                                                                         PARAM_SERVICE_GROUP_ID +
                                                                                         "}" +
                                                                                         PATH_SERVICES),
                                                                         new APIExecutorServiceMetadataDeleteAll ());
      aDeleteAllServiceMetadata.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aDeleteAllServiceMetadata);
    }
    // Add a single Endpoint to a ServiceMetadata since 8.5.0
    if (bWritable)
    {
      final APIDescriptor aPutServiceMetadataEndpoint = new APIDescriptor (APIPath.put ("/{" +
                                                                                        PARAM_SERVICE_GROUP_ID +
                                                                                        "}" +
                                                                                        PATH_SERVICES +
                                                                                        "/{" +
                                                                                        PARAM_DOCUMENT_TYPE_ID +
                                                                                        "}/{" +
                                                                                        PARAM_PROCESS_ID +
                                                                                        "}"),
                                                                           new APIExecutorServiceMetadataEndpointPut ());
      aPutServiceMetadataEndpoint.allowedMimeTypes ()
                                 .addAll (CMimeType.TEXT_XML.getAsString (), CMimeType.APPLICATION_XML.getAsString ());
      aPutServiceMetadataEndpoint.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aPutServiceMetadataEndpoint);
    }
    // Delete a single process of a ServiceMetadata since 8.1.8
    if (bWritable)
    {
      final APIDescriptor aDeleteServiceMetadataProcess = new APIDescriptor (APIPath.delete ("/{" +
                                                                                             PARAM_SERVICE_GROUP_ID +
                                                                                             "}" +
                                                                                             PATH_SERVICES +
                                                                                             "/{" +
                                                                                             PARAM_DOCUMENT_TYPE_ID +
                                                                                             "}/{" +
                                                                                             PARAM_PROCESS_ID +
                                                                                             "}"),
                                                                             new APIExecutorServiceMetadataProcessDelete ());
      aDeleteServiceMetadataProcess.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aDeleteServiceMetadataProcess);
    }

    // Bulk change of endpoints since 8.7.0
    if (bWritable)
    {
      final APIDescriptor aBulkChangeEndpointURL = new APIDescriptor (APIPath.post (PATH_ENDPOINTS +
                                                                                    "/url/bulk-change"),
                                                                      new APIExecutorEndpointURLBulkChangePost ());
      aBulkChangeEndpointURL.allowedMimeTypes ().add (CMimeType.APPLICATION_JSON.getAsString ());
      aBulkChangeEndpointURL.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aBulkChangeEndpointURL);
    }
    if (bWritable)
    {
      final APIDescriptor aBulkChangeEndpointTechnicalContactURL = new APIDescriptor (APIPath.post (PATH_ENDPOINTS +
                                                                                                    "/technicalcontacturl/bulk-change"),
                                                                                      new APIExecutorEndpointTechnicalContactURLBulkChangePost ());
      aBulkChangeEndpointTechnicalContactURL.allowedMimeTypes ().add (CMimeType.APPLICATION_JSON.getAsString ());
      aBulkChangeEndpointTechnicalContactURL.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aBulkChangeEndpointTechnicalContactURL);
    }
    if (bWritable)
    {
      final APIDescriptor aBulkChangeEndpointServiceValidity = new APIDescriptor (APIPath.post (PATH_ENDPOINTS +
                                                                                                "/servicevalidity/bulk-change"),
                                                                                  new APIExecutorEndpointServiceValidityBulkChangePost ());
      aBulkChangeEndpointServiceValidity.allowedMimeTypes ().add (CMimeType.APPLICATION_JSON.getAsString ());
      aBulkChangeEndpointServiceValidity.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aBulkChangeEndpointServiceValidity);
    }
    if (bWritable)
    {
      final APIDescriptor aBulkChangeEndpointCertificate = new APIDescriptor (APIPath.post (PATH_ENDPOINTS +
                                                                                            "/certificate/bulk-change"),
                                                                              new APIExecutorEndpointCertificateBulkChangePost ());
      aBulkChangeEndpointCertificate.allowedMimeTypes ().add (CMimeType.APPLICATION_JSON.getAsString ());
      aBulkChangeEndpointCertificate.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aBulkChangeEndpointCertificate);
    }

    // Custom Properties API since 8.1.0
    {
      final APIDescriptor aGetCustomProperties = new APIDescriptor (APIPath.get ("/{" +
                                                                                 PARAM_SERVICE_GROUP_ID +
                                                                                 "}" +
                                                                                 PATH_CUSTOM_PROPERTIES +
                                                                                 "/{" +
                                                                                 PARAM_CUSTOM_PROPERTY_NAME +
                                                                                 "}"),
                                                                    new APIExecutorCustomPropertyGet ());
      aGetCustomProperties.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aGetCustomProperties);
    }
    {
      final APIDescriptor aGetCustomProperties = new APIDescriptor (APIPath.get ("/{" +
                                                                                 PARAM_SERVICE_GROUP_ID +
                                                                                 "}" +
                                                                                 PATH_CUSTOM_PROPERTIES),
                                                                    new APIExecutorCustomPropertiesGet ());
      aGetCustomProperties.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aGetCustomProperties);
    }
    if (bWritable)
    {
      final APIDescriptor aPutCustomProperties = new APIDescriptor (APIPath.put ("/{" +
                                                                                 PARAM_SERVICE_GROUP_ID +
                                                                                 "}" +
                                                                                 PATH_CUSTOM_PROPERTIES),
                                                                    new APIExecutorCustomPropertiesPut ());
      aPutCustomProperties.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aPutCustomProperties);
    }
    if (bWritable)
    {
      final APIDescriptor aPutCustomProperty = new APIDescriptor (APIPath.put ("/{" +
                                                                               PARAM_SERVICE_GROUP_ID +
                                                                               "}" +
                                                                               PATH_CUSTOM_PROPERTIES +
                                                                               "/{" +
                                                                               PARAM_CUSTOM_PROPERTY_TYPE +
                                                                               "}/{" +
                                                                               PARAM_CUSTOM_PROPERTY_NAME +
                                                                               "}"),
                                                                  new APIExecutorCustomPropertyPut ());
      aPutCustomProperty.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aPutCustomProperty);
    }
    if (bWritable)
    {
      final APIDescriptor aDeleteCustomProperty = new APIDescriptor (APIPath.delete ("/{" +
                                                                                     PARAM_SERVICE_GROUP_ID +
                                                                                     "}" +
                                                                                     PATH_CUSTOM_PROPERTIES),
                                                                     new APIExecutorCustomPropertiesDelete ());
      aDeleteCustomProperty.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aDeleteCustomProperty);
    }
    if (bWritable)
    {
      final APIDescriptor aDeleteCustomProperty = new APIDescriptor (APIPath.delete ("/{" +
                                                                                     PARAM_SERVICE_GROUP_ID +
                                                                                     "}" +
                                                                                     PATH_CUSTOM_PROPERTIES +
                                                                                     "/{" +
                                                                                     PARAM_CUSTOM_PROPERTY_NAME +
                                                                                     "}"),
                                                                     new APIExecutorCustomPropertyDelete ());
      aDeleteCustomProperty.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aDeleteCustomProperty);
    }

    // Extended Query APIs since 5.3.0
    {
      final APIDescriptor aSMPQueryEndpoints = new APIDescriptor (APIPath.get ("/smpquery/{" +
                                                                               PARAM_SERVICE_GROUP_ID +
                                                                               "}/{" +
                                                                               PARAM_DOCUMENT_TYPE_ID +
                                                                               "}"),
                                                                  new APIExecutorQueryGetServiceMetadata ());
      aSMPQueryEndpoints.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aSMPQueryEndpoints);
    }

    {
      final APIDescriptor aSMPQueryDocTypes = new APIDescriptor (APIPath.get ("/smpquery/{" +
                                                                              PARAM_SERVICE_GROUP_ID +
                                                                              "}"), new APIExecutorQueryGetDocTypes ());
      aSMPQueryDocTypes.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aSMPQueryDocTypes);
    }

    {
      final APIDescriptor aSMPQueryBusinessCard = new APIDescriptor (APIPath.get ("/businesscardquery/{" +
                                                                                  PARAM_SERVICE_GROUP_ID +
                                                                                  "}"),
                                                                     new APIExecutorQueryGetBusinessCard ());
      aSMPQueryBusinessCard.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aSMPQueryBusinessCard);
    }

    // Exchange API since 5.6.0
    if (bWritable)
    {
      final APIDescriptor aSMPExportAll = new APIDescriptor (APIPath.get ("/exchange/export/all/xml/v1"),
                                                             new APIExecutorExportAllXMLVer1 ());
      aSMPExportAll.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aSMPExportAll);
    }

    if (bWritable)
    {
      final APIDescriptor aSMPExportByOwner = new APIDescriptor (APIPath.get ("/exchange/export/byowner/{" +
                                                                              PARAM_USER_ID +
                                                                              "}/xml/v1"),
                                                                 new APIExecutorExportByOwnerXMLVer1 ());
      aSMPExportByOwner.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aSMPExportByOwner);
    }

    if (bWritable)
    {
      final APIDescriptor aSMPExportByOwner = new APIDescriptor (APIPath.get ("/exchange/export/specific/{" +
                                                                              PARAM_SERVICE_GROUP_ID +
                                                                              "}/xml/v1"),
                                                                 new APIExecutorExportSpecificXMLVer1 ());
      aSMPExportByOwner.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aSMPExportByOwner);
    }

    if (bWritable)
    {
      final APIDescriptor aSMPExportOMIP = new APIDescriptor (APIPath.get ("/exchange/export/outboundmigip/xml/v1"),
                                                              new APIExecutorExportOutboundMigrationInProcessXMLVer ());
      aSMPExportOMIP.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aSMPExportOMIP);
    }

    if (bWritable)
    {
      final APIDescriptor aSMPImportAll = new APIDescriptor (APIPath.put ("/exchange/import/xml/v1/{" +
                                                                          PARAM_USER_ID +
                                                                          "}"), new APIExecutorImportXMLVer1 ());
      aSMPImportAll.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aSMPImportAll);
    }

    // Migration list API since 8.6.2
    if (bWritable)
    {
      final APIDescriptor aSMPMigrateOutboundList = new APIDescriptor (APIPath.get ("/migration/outbound"),
                                                                       new APIExecutorMigrationListGet (EParticipantMigrationDirection.OUTBOUND));
      aSMPMigrateOutboundList.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aSMPMigrateOutboundList);
    }
    if (bWritable)
    {
      final APIDescriptor aSMPMigrateInboundList = new APIDescriptor (APIPath.get ("/migration/inbound"),
                                                                      new APIExecutorMigrationListGet (EParticipantMigrationDirection.INBOUND));
      aSMPMigrateInboundList.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aSMPMigrateInboundList);
    }

    // Migration API since 5.6.0
    if (bWritable)
    {
      final APIDescriptor aSMPMigrateOutboundStart = new APIDescriptor (APIPath.put ("/migration/outbound/start/{" +
                                                                                     PARAM_SERVICE_GROUP_ID +
                                                                                     "}"),
                                                                        new APIExecutorMigrationOutboundStartPut ());
      aSMPMigrateOutboundStart.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aSMPMigrateOutboundStart);
    }
    if (bWritable)
    {
      final APIDescriptor aSMPMigrateOutboundCancel = new APIDescriptor (APIPath.put ("/migration/outbound/cancel/{" +
                                                                                      PARAM_SERVICE_GROUP_ID +
                                                                                      "}"),
                                                                         new APIExecutorMigrationOutboundCancelPut ());
      aSMPMigrateOutboundCancel.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aSMPMigrateOutboundCancel);
    }
    if (bWritable)
    {
      final APIDescriptor aSMPMigrateOutboundFinalize = new APIDescriptor (APIPath.put ("/migration/outbound/finalize/{" +
                                                                                        PARAM_SERVICE_GROUP_ID +
                                                                                        "}"),
                                                                           new APIExecutorMigrationOutboundFinalizePut ());
      aSMPMigrateOutboundFinalize.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aSMPMigrateOutboundFinalize);
    }
    if (bWritable)
    {
      final APIDescriptor aSMPMigrateInbound = new APIDescriptor (APIPath.put ("/migration/inbound/{" +
                                                                               PARAM_SERVICE_GROUP_ID +
                                                                               "}/{" +
                                                                               PARAM_MIGRATION_KEY +
                                                                               "}"),
                                                                  new APIExecutorMigrationInboundFromPathPut ());
      aSMPMigrateInbound.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aSMPMigrateInbound);
    }
    if (bWritable)
    {
      final APIDescriptor aSMPMigrateInbound = new APIDescriptor (APIPath.put ("/migration/inbound"),
                                                                  new APIExecutorMigrationInboundFromXMLPut ());
      aSMPMigrateInbound.setExceptionMapper (aExceptionMapper);
      aAPIRegistry.registerAPI (aSMPMigrateInbound);
    }
  }

  @NonNull
  @Override
  protected PhotonUnifiedResponse createUnifiedResponse (@NonNull final EHttpVersion eHttpVersion,
                                                         @NonNull final EHttpMethod eHttpMethod,
                                                         @NonNull final HttpServletRequest aHttpRequest,
                                                         @NonNull final IRequestWebScope aRequestScope)
  {
    return new PhotonUnifiedResponse (eHttpVersion, eHttpMethod, aHttpRequest, aRequestScope);
  }

  @Override
  @NonNull
  protected EContinue onFilterBefore (@NonNull final IRequestWebScopeWithoutResponse aRequestScope,
                                      @NonNull final UnifiedResponse aUnifiedResponse) throws IOException,
                                                                                       ServletException
  {
    if (LOGGER.isDebugEnabled ())
    {
      LOGGER.debug ("REST Filter path variants:");
      LOGGER.debug ("a) " + LogEscapeHelper.getEscaped (aRequestScope.getRequest ().getRequestURI ()));
      LOGGER.debug ("b) " + LogEscapeHelper.getEscaped (aRequestScope.getRequest ().getRequestURL ().toString ()));
      LOGGER.debug ("c) " + LogEscapeHelper.getEscaped (aRequestScope.getRequestURIEncoded ()));
      LOGGER.debug ("d) " + LogEscapeHelper.getEscaped (aRequestScope.getRequestURLEncoded ().toString ()));
      LOGGER.debug ("e) " + LogEscapeHelper.getEscaped (aRequestScope.getRequestURIDecoded ()));
      LOGGER.debug ("f) " + LogEscapeHelper.getEscaped (aRequestScope.getRequestURLDecoded ().toString ()));
    }
    final APIPath aAPIPath = APIPath.createForFilter (aRequestScope);

    // Hard coded path with white listed requests
    if (RegExHelper.stringMatchesPattern ("^/(ajax|error|favicon.ico|logout|ping|public|resbundle|robots.txt|secure|smp-cspreporting|smp-ready|smp-status|stream)(/.*)?$",
                                          aAPIPath.getPath ()))
    {
      if (m_bReadOnly && RegExHelper.stringMatchesPattern (REGEX_READ_ONLY_BLOCKED_INTERNAL_PATHS, aAPIPath.getPath ()))
      {
        // No management GUI in read-only mode
        if (LOGGER.isDebugEnabled ())
          LOGGER.debug (LOG_PREFIX +
                        "Blocking '" +
                        LogEscapeHelper.getEscaped (aAPIPath.getPath ()) +
                        "' because the SMP runs in read-only mode");
        aUnifiedResponse.setStatus (CHttp.HTTP_NOT_FOUND);
        return EContinue.BREAK;
      }

      // Explicitly other servlet
      if (LOGGER.isDebugEnabled ())
        LOGGER.debug (LOG_PREFIX +
                      "Ignoring '" +
                      LogEscapeHelper.getEscaped (aAPIPath.getPath ()) +
                      "' because it is an application internal path.");
      return EContinue.CONTINUE;
    }

    final GlobalAPIInvoker aAPI = GlobalAPIInvoker.getInstance ();
    final InvokableAPIDescriptor aInvokableDescriptor = aAPI.getRegistry ().getAPIByPath (aAPIPath);
    if (aInvokableDescriptor == null)
    {
      if (m_bReadOnly && RegExHelper.stringMatchesPattern (REGEX_READ_ONLY_BLOCKED_SERVLET_PATHS, aAPIPath.getPath ()))
      {
        // The generic ph-oton servlets are not needed in read-only mode
        if (LOGGER.isDebugEnabled ())
          LOGGER.debug (LOG_PREFIX +
                        "Blocking '" +
                        LogEscapeHelper.getEscaped (aAPIPath.getPath ()) +
                        "' because the SMP runs in read-only mode");
        aUnifiedResponse.setStatus (CHttp.HTTP_NOT_FOUND);
        return EContinue.BREAK;
      }

      // No API match
      return EContinue.CONTINUE;
    }

    if (LOGGER.isDebugEnabled ())
      LOGGER.debug (LOG_PREFIX +
                    "Found API match for '" +
                    LogEscapeHelper.getEscaped (aAPIPath.getPath ()) +
                    "': " +
                    LogEscapeHelper.getEscaped (String.valueOf (aInvokableDescriptor)));

    // Always disable caching for GET and HEAD requests
    if (aRequestScope.getHttpMethod () == EHttpMethod.GET || aRequestScope.getHttpMethod () == EHttpMethod.HEAD)
      aUnifiedResponse.disableCaching ();
    else
    {
      // If only a status code is provided, the caching option would be ignored
      // anyway, so for other HTTP methods the caching must be done explicitly
      // per request
    }

    // Invoke API and stop
    try
    {
      // Exception handler is handled internally
      aAPI.getInvoker ().invoke (aInvokableDescriptor, aRequestScope, aUnifiedResponse);
    }
    catch (final IOException | ServletException ex)
    {
      // Re-throw
      throw ex;
    }
    catch (final Exception ex)
    {
      throw new ServletException (ex);
    }

    return EContinue.BREAK;
  }
}
