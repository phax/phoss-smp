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
package com.helger.phoss.smp;

import java.util.Locale;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.exception.InitializationException;
import com.helger.io.resource.ClassPathResource;
import com.helger.settings.ISettings;
import com.helger.settings.exchange.properties.SettingsPersistenceProperties;
import com.helger.text.locale.LocaleCache;

/**
 * This class contains global SMP server constants.
 *
 * @author Philip Helger
 */
@Immutable
public final class CSMPServer
{
  public static final Locale DEFAULT_LOCALE = LocaleCache.getInstance ().getLocale ("en", "US");

  /**
   * A regular expression pattern to validate the SMP ID.<br>
   * Update 8.0.9: allow "." as for "smptest.intercenter.it". But not at the start or the end and
   * not more then one consecutive dot.
   */
  private static final String _ALNUM = "a-z0-9";
  // Hyphen can never be the first or last char of a part
  private static final String _PART = "([" + _ALNUM + "](?:[" + _ALNUM + "\\-]*[" + _ALNUM + "]+)*)";
  public static final String PATTERN_SMP_ID = "^(?i)" + _PART + "(?:\\." + _PART + ")*$";
  public static final int MAX_LEN_SMP_ID = 64;

  /** A regular expression pattern to validate HR OIBs. */
  public static final String PATTERN_HR_OIB = "[0-9]{11}";

  public static final String HR_EXTENSION_DEFAULT_PREFIX = "hrext";
  public static final String HR_EXTENSION_NAMESPACE_URI = "http://porezna-uprava.hr/mps/extension";

  /**
   * The default time zone is (for historical reasons) UTC, but
   * https://github.com/phax/phoss-smp/issues/167 asked to make this customizable
   */
  public static final String DEFAULT_TIMEZONE = "UTC";

  public static final String LOG_SUFFIX_NO_SML_INTERACTION = " (no SML interaction)";

  public static final String SMP_SERVER_VERSION_FILENAME = "smp-server-version.properties";

  public static final boolean SML_CONFIGURATION_DEFAULT_CLIENT_CERTIFICATE_REQUIRES = true;
  public static final int MAX_LEN_ID = 45;

  /**
   * The version number of the SMP server read from the internal properties file. Never
   * <code>null</code>.
   *
   * @since 8.9.0
   */
  public static final String BUILD_VERSION;
  /**
   * The build timestamp of the SMP server read from the internal properties file. Never
   * <code>null</code>.
   *
   * @since 8.9.0
   */
  public static final String BUILD_TIMESTAMP;

  static
  {
    // Read version number
    final SettingsPersistenceProperties aSPP = new SettingsPersistenceProperties ();
    final ISettings aVersionProps = aSPP.readSettings (new ClassPathResource (SMP_SERVER_VERSION_FILENAME));
    BUILD_VERSION = aVersionProps.getAsString ("smp.version");
    if (BUILD_VERSION == null)
      throw new InitializationException ("Error determining SMP version number!");
    BUILD_TIMESTAMP = aVersionProps.getAsString ("timestamp");
    if (BUILD_TIMESTAMP == null)
      throw new InitializationException ("Error determining SMP build timestamp!");
  }

  private CSMPServer ()
  {}

  /**
   * @return The version number of the SMP server read from the internal properties file. Never
   *         <code>null</code>.
   * @deprecated Use {@link #BUILD_VERSION} instead
   */
  @NonNull
  @Deprecated (forRemoval = true, since = "8.9.0")
  public static String getVersionNumber ()
  {
    return BUILD_VERSION;
  }

  /**
   * @return The build timestamp of the SMP server read from the internal properties file. Never
   *         <code>null</code>.
   * @deprecated Use {@link #BUILD_TIMESTAMP} instead
   */
  @NonNull
  @Deprecated (forRemoval = true, since = "8.9.0")
  public static String getBuildTimestamp ()
  {
    return BUILD_TIMESTAMP;
  }
}
