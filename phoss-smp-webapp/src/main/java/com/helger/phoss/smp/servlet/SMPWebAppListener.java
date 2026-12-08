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
package com.helger.phoss.smp.servlet;

import java.net.ProxySelector;
import java.time.OffsetDateTime;
import java.util.TimeZone;

import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.bridge.SLF4JBridgeHandler;

import com.helger.annotation.OverridingMethodsMustInvokeSuper;
import com.helger.base.array.ArrayHelper;
import com.helger.base.debug.GlobalDebug;
import com.helger.base.exception.InitializationException;
import com.helger.base.id.factory.GlobalIDFactory;
import com.helger.base.id.factory.MemoryLongIDFactory;
import com.helger.base.state.ETriState;
import com.helger.base.string.StringHelper;
import com.helger.base.url.URLHelper;
import com.helger.cache.regex.RegExHelper;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.datetime.zone.PDTConfig;
import com.helger.html.hc.config.HCSettings;
import com.helger.io.resource.ClassPathResource;
import com.helger.network.proxy.ProxySelectorProxySettingsManager;
import com.helger.network.proxy.settings.IProxySettings;
import com.helger.network.proxy.settings.IProxySettingsProvider;
import com.helger.network.proxy.settings.ProxySettingsManager;
import com.helger.pd.client.PDClient;
import com.helger.pd.client.PDClientConfiguration;
import com.helger.pd.client.PDHttpClientSettings;
import com.helger.peppolid.IParticipantIdentifier;
import com.helger.phoss.smp.CSMPServer;
import com.helger.phoss.smp.ESMPRESTType;
import com.helger.phoss.smp.app.PDClientProvider;
import com.helger.phoss.smp.app.SMPSecurity;
import com.helger.phoss.smp.app.SMPWebAppConfiguration;
import com.helger.phoss.smp.config.SMPConfigProvider;
import com.helger.phoss.smp.config.SMPHttpConfiguration;
import com.helger.phoss.smp.config.SMPServerConfiguration;
import com.helger.phoss.smp.domain.SMPMetaManager;
import com.helger.phoss.smp.domain.businesscard.ISMPBusinessCard;
import com.helger.phoss.smp.domain.businesscard.ISMPBusinessCardCallback;
import com.helger.phoss.smp.domain.businesscard.ISMPBusinessCardManager;
import com.helger.phoss.smp.domain.serviceinfo.ISMPServiceInformation;
import com.helger.phoss.smp.domain.serviceinfo.ISMPServiceInformationCallback;
import com.helger.phoss.smp.exchange.ServiceGroupExportPurgeJob;
import com.helger.phoss.smp.nicename.NiceNameHandler;
import com.helger.phoss.smp.settings.ISMPSettings;
import com.helger.phoss.smp.ui.SMPCommonUI;
import com.helger.phoss.smp.ui.SMPHelpUI;
import com.helger.phoss.smp.ui.ajax.CAjax;
import com.helger.phoss.smp.ui.pub.MenuPublic;
import com.helger.phoss.smp.ui.secure.MenuSecure;
import com.helger.photon.ajax.IAjaxRegistry;
import com.helger.photon.bootstrap5.pages.utils.BasePageUtilsHttpClient;
import com.helger.photon.bootstrap5.pages.utils.BasePageUtilsHttpClient.HttpClientConfig;
import com.helger.photon.bootstrap5.servlet.WebAppListenerBootstrap;
import com.helger.photon.core.appid.CApplicationID;
import com.helger.photon.core.appid.PhotonGlobalState;
import com.helger.photon.core.configfile.ConfigurationFile;
import com.helger.photon.core.configfile.ConfigurationFileManager;
import com.helger.photon.core.configfile.EConfigurationFileSyntax;
import com.helger.photon.core.locale.ILocaleManager;
import com.helger.photon.core.menu.MenuTree;
import com.helger.photon.core.requestparam.RequestParameterHandlerURLPathNamed;
import com.helger.photon.core.requestparam.RequestParameterManager;
import com.helger.photon.io.PhotonWorkerPool;
import com.helger.quartz.TriggerKey;
import com.helger.schedule.quartz.GlobalQuartzScheduler;
import com.helger.servlet.ServletContextPathHolder;
import com.helger.servlet.ServletSettings;
import com.helger.servlet.StaticServerInfo;
import com.helger.servlet.response.UnifiedResponseDefaultSettings;
import com.helger.smpclient.config.SMPClientConfiguration;
import com.helger.wsclient.WSHelper;
import com.helger.xservlet.requesttrack.RequestTrackerSettings;

import jakarta.annotation.Nullable;
import jakarta.servlet.ServletContext;

/**
 * Special SMP web application listener. This is the entry point for application startup.
 *
 * @author Philip Helger
 */
public class SMPWebAppListener extends WebAppListenerBootstrap
{
  private static final class SMPBusinessCardAutoUpdateCallback implements ISMPBusinessCardCallback
  {
    public void onSMPBusinessCardCreatedOrUpdated (@NonNull final ISMPBusinessCard aBusinessCard,
                                                   final boolean bSyncToDirectory)
    {
      if (bSyncToDirectory)
      {
        final PDClient aPDClient = _getDirectoryAutoUpdateClient ();
        if (aPDClient != null)
        {
          final IParticipantIdentifier aPID = aBusinessCard.getParticipantIdentifier ();

          // Notify PD server: add
          PhotonWorkerPool.getInstance ()
                          .run ("Add '" +
                                aPID.getURIEncoded () +
                                "' to the " +
                                SMPWebAppConfiguration.getDirectoryName (),
                                () -> aPDClient.addServiceGroupToIndex (aPID));
        }
      }
    }

    public void onSMPBusinessCardDeleted (@NonNull final ISMPBusinessCard aBusinessCard, final boolean bSyncToDirectory)
    {
      if (bSyncToDirectory)
      {
        final PDClient aPDClient = _getDirectoryAutoUpdateClient ();
        if (aPDClient != null)
        {
          final IParticipantIdentifier aPID = aBusinessCard.getParticipantIdentifier ();

          // Notify PD server: delete
          // Both calls must happen in a single task, so that their order is
          // maintained
          PhotonWorkerPool.getInstance ()
                          .run ("Delete '" +
                                aPID.getURIEncoded () +
                                "' from the " +
                                SMPWebAppConfiguration.getDirectoryName (),
                                () -> {
                                  // "Add" before "delete" to make sure it works
                                  // This will update the ownership in the
                                  // Directory, in case a certificate change
                                  // happened since the last time
                                  aPDClient.addServiceGroupToIndex (aPID);

                                  // This is the actual delete call
                                  aPDClient.deleteServiceGroupFromIndex (aPID);
                                });
        }
      }
    }
  }

  private static final class SMPServiceInformationDirectoryAutoUpdateCallback implements ISMPServiceInformationCallback
  {
    private final ISMPBusinessCardManager m_aBusinessCardMgr;

    private SMPServiceInformationDirectoryAutoUpdateCallback (final ISMPBusinessCardManager aBusinessCardMgr)
    {
      m_aBusinessCardMgr = aBusinessCardMgr;
    }

    @Override
    public void onSMPServiceInformationCreated (@NonNull final ISMPServiceInformation aServiceInformation)
    {
      final PDClient aPDClient = _getDirectoryAutoUpdateClient ();
      if (aPDClient != null)
      {
        // Only if a business card is present
        final IParticipantIdentifier aPID = aServiceInformation.getServiceGroupParticipantIdentifier ();
        if (m_aBusinessCardMgr.containsSMPBusinessCardOfID (aPID))
        {
          // Notify PD server: update
          PhotonWorkerPool.getInstance ()
                          .run ("Add '" +
                                aPID.getURIEncoded () +
                                "' to the " +
                                SMPWebAppConfiguration.getDirectoryName (),
                                () -> aPDClient.addServiceGroupToIndex (aPID));
        }
      }
    }

    @Override
    public void onSMPServiceInformationUpdated (@NonNull final ISMPServiceInformation aServiceInformation)
    {
      onSMPServiceInformationCreated (aServiceInformation);
    }

    @Override
    public void onSMPServiceInformationDeleted (@NonNull final ISMPServiceInformation aServiceInformation)
    {
      onSMPServiceInformationCreated (aServiceInformation);
    }
  }

  private static final String COOKIE_ATTR_SAMESITE = "SameSite";

  private static final Logger LOGGER = LoggerFactory.getLogger (SMPWebAppListener.class);
  private static OffsetDateTime s_aStartupDateTime;

  private final ICommonsList <IProxySettingsProvider> m_aProxySettingsProvider = new CommonsArrayList <> ();
  private TriggerKey m_aExportPurgeJobTrigger;

  /**
   * Get the Directory client to be used for an automatic update. Everything that requires an open
   * request scope - the SMP settings and the creation of the client - happens in the calling
   * thread, so that the returned client can afterwards be used in a {@link PhotonWorkerPool}
   * thread.
   *
   * @return <code>null</code> if the Directory integration or the automatic update is disabled, or
   *         if no Directory host name is configured.
   */
  @Nullable
  private static PDClient _getDirectoryAutoUpdateClient ()
  {
    final ISMPSettings aSettings = SMPMetaManager.getSettings ();
    if (!aSettings.isDirectoryIntegrationEnabled () || !aSettings.isDirectoryIntegrationAutoUpdate ())
      return null;

    final PDClient ret = PDClientProvider.getInstance ().getPDClientOrNull ();
    if (ret == null)
      LOGGER.warn ("Failed to create the " +
                   SMPWebAppConfiguration.getDirectoryName () +
                   " client component - not performing the automatic update");
    return ret;
  }

  @Nullable
  public static OffsetDateTime getStartupDateTime ()
  {
    return s_aStartupDateTime;
  }

  @Override
  @Nullable
  protected String getInitParameterDebug (@NonNull final ServletContext aSC)
  {
    return SMPWebAppConfiguration.getGlobalDebug ();
  }

  @Override
  @Nullable
  protected String getInitParameterProduction (@NonNull final ServletContext aSC)
  {
    return SMPWebAppConfiguration.getGlobalProduction ();
  }

  @Override
  @Nullable
  protected String getDataPath (@NonNull final ServletContext aSC)
  {
    return SMPWebAppConfiguration.getDataPath ();
  }

  @Override
  protected boolean shouldCheckFileAccess (@NonNull final ServletContext aSC)
  {
    return SMPWebAppConfiguration.isCheckFileAccess ();
  }

  @Override
  @Nullable
  protected String getInitParameterServerURL (@NonNull final ServletContext aSC, final boolean bProductionMode)
  {
    // This is internally set in "StaticServerInfo" class
    final String sPublicURL = SMPServerConfiguration.getPublicServerURL ();
    if (StringHelper.isNotEmpty (sPublicURL))
    {
      // Check validity (see #237)
      if (URLHelper.getAsURL (sPublicURL, false) != null)
        return sPublicURL;

      final String sErrorMsg = "The configured public URL '" + sPublicURL + "' is not a valid URL!";
      LOGGER.error (sErrorMsg);
      throw new InitializationException (sErrorMsg);
    }
    return null;
  }

  private static void _initTimeZone ()
  {
    final String sDesiredTimeZone = SMPServerConfiguration.getTimeZoneOrDefault ();

    // Check if the timezone is supported
    if (!ArrayHelper.contains (TimeZone.getAvailableIDs (), sDesiredTimeZone))
    {
      final String sErrorMsg = "The default time zone '" + sDesiredTimeZone + "' is not supported!";
      LOGGER.error (sErrorMsg);
      throw new InitializationException (sErrorMsg);
    }
    // Set the default timezone
    if (PDTConfig.setDefaultDateTimeZoneID (sDesiredTimeZone).isFailure ())
    {
      final String sErrorMsg = "Failed to set default time zone to '" + sDesiredTimeZone + "'!";
      LOGGER.error (sErrorMsg);
      throw new InitializationException (sErrorMsg);
    }
    LOGGER.info ("Set default timezone to '" + sDesiredTimeZone + "'");
  }

  @Override
  protected void initGlobalIDFactory ()
  {
    if (SMPMetaManager.isReadOnly ())
    {
      // No persistent IDs are needed in read-only mode, and nothing must be written
      GlobalIDFactory.setPersistentLongIDFactory (new MemoryLongIDFactory ());
      GlobalIDFactory.setPersistentIntIDFactory (() -> (int) GlobalIDFactory.getNewPersistentLongID ());
    }
    else
      super.initGlobalIDFactory ();
  }

  @Override
  protected void onTheVeryBeginning (final ServletContext aSC)
  {
    super.onTheVeryBeginning (aSC);

    _initTimeZone ();

    // Must be before the global ID factory and the backend are initialized
    final boolean bReadOnly = SMPServerConfiguration.isReadOnly ();
    SMPMetaManager.setReadOnly (bReadOnly);
    if (bReadOnly)
      LOGGER.warn ("This SMP runs in READ-ONLY mode (configuration property '" +
                   SMPServerConfiguration.KEY_SMP_READONLY +
                   "'). The management GUI and all writing REST APIs are disabled, and the backend is never modified.");
  }

  /**
   * Set the "Secure" flag of the session cookie, based on the configuration. This must happen
   * before the {@link ServletContext} is initialized, because afterwards the session cookie
   * configuration is immutable. See issue #563.
   *
   * @param aSC
   *        ServletContext. Never <code>null</code>.
   */
  private static void _initSessionCookieSecure (@NonNull final ServletContext aSC)
  {
    final ETriState eSecure = SMPWebAppConfiguration.getSessionCookieSecure ();
    final boolean bSecure;
    if (eSecure.isDefined ())
    {
      // Explicitly configured
      bSecure = eSecure.getAsBooleanValue ();
    }
    else
    {
      // Automatic mode - only enable it, if the public URL is an https URL, so that an existing
      // setting from the "web.xml" or from the application server is never disabled
      if (!StringHelper.startsWith (SMPServerConfiguration.getPublicServerURL (), "https://"))
      {
        LOGGER.info ("Not touching the 'Secure' flag of the session cookie, because no https public URL is configured");
        return;
      }
      bSecure = true;
    }

    try
    {
      aSC.getSessionCookieConfig ().setSecure (bSecure);
      LOGGER.info ("Set the 'Secure' flag of the session cookie to " + bSecure);
    }
    catch (final IllegalStateException | UnsupportedOperationException ex)
    {
      LOGGER.warn ("Failed to set the 'Secure' flag of the session cookie to " + bSecure + ": " + ex.getMessage ());
    }
  }

  /**
   * Get the canonical spelling of the provided "SameSite" value.
   *
   * @param sValue
   *        The configured value. May be <code>null</code>.
   * @return <code>null</code> if the provided value is not a valid "SameSite" value.
   */
  @Nullable
  private static String _getCanonicalSameSite (@Nullable final String sValue)
  {
    if (SMPWebAppConfiguration.SESSION_COOKIE_SAMESITE_STRICT.equalsIgnoreCase (sValue))
      return SMPWebAppConfiguration.SESSION_COOKIE_SAMESITE_STRICT;
    if (SMPWebAppConfiguration.SESSION_COOKIE_SAMESITE_LAX.equalsIgnoreCase (sValue))
      return SMPWebAppConfiguration.SESSION_COOKIE_SAMESITE_LAX;
    if (SMPWebAppConfiguration.SESSION_COOKIE_SAMESITE_NONE.equalsIgnoreCase (sValue))
      return SMPWebAppConfiguration.SESSION_COOKIE_SAMESITE_NONE;
    return null;
  }

  /**
   * Set the "SameSite" attribute of the session cookie, based on the configuration. This must
   * happen before the {@link ServletContext} is initialized, because afterwards the session cookie
   * configuration is immutable. See issue #565.
   *
   * @param aSC
   *        ServletContext. Never <code>null</code>.
   */
  private static void _initSessionCookieSameSite (@NonNull final ServletContext aSC)
  {
    final String sConfiguredSameSite = SMPWebAppConfiguration.getSessionCookieSameSite ();
    if (StringHelper.isEmpty (sConfiguredSameSite))
    {
      LOGGER.info ("Not touching the 'SameSite' attribute of the session cookie, as configured");
      return;
    }

    String sSameSite = _getCanonicalSameSite (sConfiguredSameSite);
    if (sSameSite == null)
    {
      sSameSite = SMPWebAppConfiguration.DEFAULT_SESSION_COOKIE_SAMESITE;
      LOGGER.warn ("The value '" +
                   sConfiguredSameSite +
                   "' of the configuration property '" +
                   SMPWebAppConfiguration.WEBAPP_KEY_SESSION_COOKIE_SAMESITE +
                   "' is invalid. Only '" +
                   SMPWebAppConfiguration.SESSION_COOKIE_SAMESITE_STRICT +
                   "', '" +
                   SMPWebAppConfiguration.SESSION_COOKIE_SAMESITE_LAX +
                   "' and '" +
                   SMPWebAppConfiguration.SESSION_COOKIE_SAMESITE_NONE +
                   "' are allowed. Using '" +
                   sSameSite +
                   "' instead.");
    }

    try
    {
      aSC.getSessionCookieConfig ().setAttribute (COOKIE_ATTR_SAMESITE, sSameSite);
      LOGGER.info ("Set the 'SameSite' attribute of the session cookie to '" + sSameSite + "'");

      // Browsers reject a "SameSite=None" cookie that is not "Secure"
      if (SMPWebAppConfiguration.SESSION_COOKIE_SAMESITE_NONE.equals (sSameSite) &&
          !aSC.getSessionCookieConfig ().isSecure ())
      {
        LOGGER.warn ("The session cookie uses 'SameSite=" +
                     SMPWebAppConfiguration.SESSION_COOKIE_SAMESITE_NONE +
                     "' but it is not marked as 'Secure' - browsers will reject such a cookie. Set the configuration property '" +
                     SMPWebAppConfiguration.WEBAPP_KEY_SESSION_COOKIE_SECURE +
                     "' to 'true' to fix this.");
      }
    }
    catch (final IllegalStateException | UnsupportedOperationException ex)
    {
      LOGGER.warn ("Failed to set the 'SameSite' attribute of the session cookie to '" +
                   sSameSite +
                   "': " +
                   ex.getMessage ());
    }
  }

  @Override
  @OverridingMethodsMustInvokeSuper
  protected void beforeContextInitialized (@NonNull final ServletContext aSC)
  {
    super.beforeContextInitialized (aSC);

    // Must be first, because the "SameSite" handling checks the "Secure" flag
    _initSessionCookieSecure (aSC);
    _initSessionCookieSameSite (aSC);
  }

  protected void showLogo ()
  {
    // Created with: https://www.asciiart.eu/text-to-ascii-art
    LOGGER.info ("       _                     ____  __  __ ____");
    LOGGER.info (" _ __ | |__   ___  ___ ___  / ___||  \\/  |  _ \\");
    LOGGER.info ("| '_ \\| '_ \\ / _ \\/ __/ __| \\___ \\| |\\/| | |_) |");
    LOGGER.info ("| |_) | | | | (_) \\__ \\__ \\  ___) | |  | |  __/ ");
    LOGGER.info ("| .__/|_| |_|\\___/|___/___/ |____/|_|  |_|_|");
    // Ensure version is always right aligned
    // Use 20 chars to also cater for "SNAPSHOT" versions
    final String sSpaces = StringHelper.getRepeated (' ', Math.max (20 - CSMPServer.getVersionNumber ().length (), 0));
    LOGGER.info ("|_|                        " + sSpaces + "v" + CSMPServer.getVersionNumber ());
  }

  private static boolean _hasStaticServerInfoPath ()
  {
    if (!StaticServerInfo.isSet ())
      return false;

    final String sCtx = StaticServerInfo.getInstance ().getContextPath ();
    return StringHelper.isNotEmpty (sCtx) && !sCtx.equals ("/");
  }

  @Override
  protected void initGlobalSettings ()
  {
    s_aStartupDateTime = SMPMetaManager.getTimestampMgr ().getCurrentDateTimeUTC ();

    showLogo ();

    // Enable JaxWS debugging?
    if (SMPWebAppConfiguration.isGlobalDebugJaxWS ())
      WSHelper.setMetroDebugSystemProperties (true);

    // JUL to SLF4J
    SLF4JBridgeHandler.removeHandlersForRootLogger ();
    SLF4JBridgeHandler.install ();

    // Set configs with variables
    PDClientConfiguration.setConfig (SMPConfigProvider.getConfig ());
    SMPClientConfiguration.setConfig (SMPConfigProvider.getConfig ());

    if (SMPServerConfiguration.isForceRoot ())
    {
      // Avoid inconsistency
      if (_hasStaticServerInfoPath ())
      {
        throw new InitializationException ("You cannot use cannot use a custom public URL containing a path ('" +
                                           StaticServerInfo.getInstance ().getFullContextPath () +
                                           "') and forcing it to root in the same time (via configuration property '" +
                                           SMPServerConfiguration.KEY_SMP_FORCE_ROOT +
                                           "').");
      }

      // Enforce an empty context path according to the specs!
      ServletContextPathHolder.setCustomContextPath ("");
    }
    else
      if (_hasStaticServerInfoPath ())
      {
        // Enforce the provided context path according to the specs!
        ServletContextPathHolder.setCustomContextPath (StaticServerInfo.getInstance ().getContextPath ());
      }

    RequestParameterManager.getInstance ().setParameterHandler (new RequestParameterHandlerURLPathNamed ());
    if (!GlobalDebug.isProductionMode ())
    {
      RequestTrackerSettings.setLongRunningRequestsCheckEnabled (false);
      RequestTrackerSettings.setParallelRunningRequestsCheckEnabled (false);
    }

    // Handled via the XServletSettings instead
    UnifiedResponseDefaultSettings.setReferrerPolicy (null);
    UnifiedResponseDefaultSettings.setXFrameOptions (null, null);
    if (StringHelper.startsWith (SMPServerConfiguration.getPublicServerURL (), "http://"))
    {
      // Only applicable for https
      UnifiedResponseDefaultSettings.removeStrictTransportSecurity ();
    }

    // Make sure the nonce attributes are used
    // Required for CSP to work
    HCSettings.setUseNonceInScript (true);
    HCSettings.setUseNonceInStyle (true);

    // Don't add the session ID in the URL (since 7.2.3)
    ServletSettings.setEncodeURLs (false);

    // Avoid writing unnecessary stuff
    // Never write statistics in read-only mode
    setHandleStatisticsOnEnd (!SMPMetaManager.isReadOnly () && SMPWebAppConfiguration.isPersistStatisticsOnEnd ());

    // Check SMP ID
    {
      final String sSMPID = SMPServerConfiguration.getSMLSMPID ();
      if (StringHelper.isEmpty (sSMPID))
        throw new InitializationException ("The SMP ID is missing. It must match the regular expression '" +
                                           CSMPServer.PATTERN_SMP_ID +
                                           "'!");
      if (sSMPID.length () > CSMPServer.MAX_LEN_SMP_ID)
        throw new InitializationException ("The SMP ID length (" +
                                           sSMPID.length () +
                                           ") exceeds the maximum length of " +
                                           CSMPServer.MAX_LEN_SMP_ID +
                                           " characters");
      if (!RegExHelper.stringMatchesPattern (CSMPServer.PATTERN_SMP_ID, sSMPID))
        throw new InitializationException ("The provided SMP ID '" +
                                           sSMPID +
                                           "' is not valid when used as a DNS name. It must match the regular expression '" +
                                           CSMPServer.PATTERN_SMP_ID +
                                           "'!");
      LOGGER.info ("This SMP has the ID '" + sSMPID + "'");
    }

    LOGGER.info ("This SMP uses REST API type '" + SMPServerConfiguration.getRESTType () + "'");

    // Check other consistency stuff
    if (SMPWebAppConfiguration.isImprintEnabled () && StringHelper.isEmpty (SMPWebAppConfiguration.getImprintText ()))
      LOGGER.warn ("The custom Imprint is enabled in the configuration, but no imprint text is configured. Therefore no imprint will be shown.");

    // Check the SMP hostname for SML interaction
    final String sSMLSMPHostName = SMPServerConfiguration.getSMLSMPHostname ();
    if (StringHelper.isNotEmpty (sSMLSMPHostName))
    {
      // Ensure prefix
      if (!sSMLSMPHostName.startsWith ("http://") && !sSMLSMPHostName.startsWith ("https://"))
        throw new InitializationException ("The value of the configuration property '" +
                                           SMPServerConfiguration.KEY_SML_SMP_HOSTNAME +
                                           "' MUST start with http:// or https://");
    }

    if (SMPServerConfiguration.isHREdeliveryExtensionMode ())
    {
      // Okay, the configuration wants to run in HR eDelivery extension mode

      // Must be BDXR1 mode
      if (SMPServerConfiguration.getRESTType () != ESMPRESTType.OASIS_BDXR_V1)
        throw new InitializationException ("The HR eDelivery Extension mode only works with the REST type OASIS BDXR SMP v1");

      // Check AP OIB
      final String sAPOIB = SMPServerConfiguration.getHREdeliveryAccessPointOIB ();
      if (StringHelper.isEmpty (sAPOIB))
        throw new InitializationException ("When using HR eDelivery Extension mode, an AccessPoint OIB must be provided and it must match the regular expression '" +
                                           CSMPServer.PATTERN_HR_OIB +
                                           "'!");
      if (!RegExHelper.stringMatchesPattern (CSMPServer.PATTERN_HR_OIB, sAPOIB))
        throw new InitializationException ("The provided HR AccessPoint OIB '" +
                                           sAPOIB +
                                           "' is not valid. It must match the regular expression '" +
                                           CSMPServer.PATTERN_HR_OIB +
                                           "'!");
    }
  }

  @Override
  public void initLocales (@NonNull final ILocaleManager aLocaleMgr)
  {
    aLocaleMgr.registerLocale (CSMPServer.DEFAULT_LOCALE);
    aLocaleMgr.setDefaultLocale (CSMPServer.DEFAULT_LOCALE);
  }

  @Override
  protected void initMenu ()
  {
    // Determine backend
    // Required before menu!
    SMPMetaManager.initBackendFromConfiguration ();

    // Create all menu items
    {
      LOGGER.info ("Initializing public menu");
      final MenuTree aMenuTree = new MenuTree ();
      MenuPublic.init (aMenuTree);
      PhotonGlobalState.state (CApplicationID.APP_ID_PUBLIC).setMenuTree (aMenuTree);
    }
    {
      final MenuTree aMenuTree = new MenuTree ();
      if (SMPMetaManager.isReadOnly ())
      {
        // No management GUI in read-only mode - the secure menu stays empty
        LOGGER.info ("Not initializing the secure menu, because the SMP runs in read-only mode");
      }
      else
      {
        LOGGER.info ("Initializing secure menu");
        MenuSecure.init (aMenuTree);
      }
      PhotonGlobalState.state (CApplicationID.APP_ID_SECURE).setMenuTree (aMenuTree);
    }
  }

  @Override
  protected void initAjax (@NonNull final IAjaxRegistry aAjaxRegistry)
  {
    // All Ajax functions are only used by the management GUI
    if (!SMPMetaManager.isReadOnly ())
      CAjax.init (aAjaxRegistry);
  }

  @Override
  protected void initSecurity ()
  {
    // Set all security related stuff
    SMPSecurity.init ();
  }

  @Override
  protected void initUI ()
  {
    // UI stuff of the management GUI
    if (!SMPMetaManager.isReadOnly ())
    {
      SMPCommonUI.init ();
      SMPHelpUI.init ();
    }
  }

  @Override
  protected void initManagers ()
  {
    {
      LOGGER.info ("Init of ConfigurationFileManager");
      final ConfigurationFileManager aCFM = ConfigurationFileManager.getInstance ();
      aCFM.registerConfigurationFile (new ConfigurationFile (new ClassPathResource ("log4j2.xml")).setDescription ("Log4J2 configuration")
                                                                                                  .setSyntaxHighlightLanguage (EConfigurationFileSyntax.XML));
      aCFM.registerAll (SMPConfigProvider.getConfig ());
      aCFM.registerAll (PDClientConfiguration.getConfig ());
    }

    NiceNameHandler.reloadNames ();

    if (!SMPMetaManager.isReadOnly ())
    {
      // In read-only mode nothing changes, so no Directory update is needed
      LOGGER.info ("Init of Directory client stuff");

      // If the SMP settings change, the PD client must be re-created
      SMPMetaManager.getSettingsMgr ().callbacks ().add (x -> PDClientProvider.getInstance ().resetPDClient ());

      // Callback on BusinessCard manager - if something happens, notify PD
      // server
      final ISMPBusinessCardManager aBusinessCardMgr = SMPMetaManager.getBusinessCardMgr ();
      if (aBusinessCardMgr != null)
      {
        aBusinessCardMgr.bcCallbacks ().add (new SMPBusinessCardAutoUpdateCallback ());

        // If a service information is create, updated or deleted, also update
        // Business Card at PD
        SMPMetaManager.getServiceInformationMgr ()
                      .serviceInformationCallbacks ()
                      .add (new SMPServiceInformationDirectoryAutoUpdateCallback (aBusinessCardMgr));
      }
    }

    final IProxySettings aProxyHttp = SMPHttpConfiguration.getAsHttpProxySettings ();
    final IProxySettings aProxyHttps = SMPHttpConfiguration.getAsHttpsProxySettings ();
    if (aProxyHttp != null || aProxyHttps != null)
    {
      LOGGER.info ("Init of HTTP and Proxy settings");

      // Register global proxy servers
      ProxySelectorProxySettingsManager.setAsDefault (true);
      if (aProxyHttp != null)
      {
        // Register a handler that returns the "http" proxy, if an "http" URL is
        // requested
        final IProxySettingsProvider aPSP = (sProtocol, sHost, nPort) -> "http".equals (sProtocol)
                                                                                                   ? new CommonsArrayList <> (aProxyHttp)
                                                                                                   : null;
        ProxySettingsManager.registerProvider (aPSP);
        m_aProxySettingsProvider.add (aPSP);
      }
      if (aProxyHttps != null)
      {
        // Register a handler that returns the "https" proxy, if an "https" URL
        // is requested
        final IProxySettingsProvider aPSP = (sProtocol, sHost, nPort) -> "https".equals (sProtocol)
                                                                                                    ? new CommonsArrayList <> (aProxyHttps)
                                                                                                    : null;
        ProxySettingsManager.registerProvider (aPSP);
        m_aProxySettingsProvider.add (aPSP);
      }
    }

    // Special http client config
    BasePageUtilsHttpClient.HttpClientConfigRegistry.register (new HttpClientConfig ("directoryclient",
                                                                                     "Directory client settings",
                                                                                     PDHttpClientSettings::new));

    LOGGER.info ("Finished init of managers");
  }

  @Override
  protected void initJobs ()
  {
    // Delete the outdated Service Group export files once a day
    // No exports can be created in read-only mode
    if (!SMPMetaManager.isReadOnly ())
      m_aExportPurgeJobTrigger = ServiceGroupExportPurgeJob.schedule ();
  }

  @Override
  @OverridingMethodsMustInvokeSuper
  protected void beforeContextDestroyed (@NonNull final ServletContext aSC)
  {
    if (m_aExportPurgeJobTrigger != null)
    {
      GlobalQuartzScheduler.getInstance ().unscheduleJob (m_aExportPurgeJobTrigger);
      m_aExportPurgeJobTrigger = null;
    }

    // Explicitly unregister all proxy setting providers
    for (final IProxySettingsProvider aPSP : m_aProxySettingsProvider)
      ProxySettingsManager.unregisterProvider (aPSP);

    // Cleanup proxy selector (avoid ClassLoader leak)
    if (ProxySelectorProxySettingsManager.isDefault ())
      ProxySelector.setDefault (null);

    // Reset for unit tests
    BasePageUtilsHttpClient.HttpClientConfigRegistry.setToDefault ();
    super.beforeContextDestroyed (aSC);
  }
}
