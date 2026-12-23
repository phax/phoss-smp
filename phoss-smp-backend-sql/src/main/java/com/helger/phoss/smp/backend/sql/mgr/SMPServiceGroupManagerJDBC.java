/*
 * Copyright (C) 2019-2026 Philip Helger and contributors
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
package com.helger.phoss.smp.backend.sql.mgr;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.function.Supplier;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.CheckForSigned;
import com.helger.annotation.Nonempty;
import com.helger.annotation.Nonnegative;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.annotation.style.ReturnsMutableObject;
import com.helger.base.callback.CallbackList;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.equals.EqualsHelper;
import com.helger.base.log.LogEscapeHelper;
import com.helger.base.numeric.mutable.MutableBoolean;
import com.helger.base.state.EChange;
import com.helger.base.state.ESuccess;
import com.helger.base.string.StringHelper;
import com.helger.base.wrapper.Wrapper;
import com.helger.cache.impl.ManualCache;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.CommonsHashSet;
import com.helger.collection.commons.ICommonsList;
import com.helger.collection.commons.ICommonsSet;
import com.helger.collection.paging.IPagingSpec;
import com.helger.collection.paging.PagingSpec;
import com.helger.datetime.domain.IHasLastModificationOffsetDateTime;
import com.helger.db.api.paging.DBSearchCondition;
import com.helger.db.api.paging.DBTableColumnHelper;
import com.helger.db.jdbc.callback.ConstantPreparedStatementDataProvider;
import com.helger.db.jdbc.executor.DBExecutor;
import com.helger.db.jdbc.executor.DBResultRow;
import com.helger.db.jdbc.executor.DBTimestampUTC;
import com.helger.db.jdbc.mgr.AbstractJDBCEnabledManager;
import com.helger.json.IJsonArray;
import com.helger.json.serialize.JsonReader;
import com.helger.peppolid.CIdentifier;
import com.helger.peppolid.IParticipantIdentifier;
import com.helger.peppolid.simple.participant.SimpleParticipantIdentifier;
import com.helger.phoss.smp.backend.sql.SMPJDBCQueryHelper;
import com.helger.phoss.smp.domain.SMPMetaManager;
import com.helger.phoss.smp.domain.pmigration.EParticipantMigrationDirection;
import com.helger.phoss.smp.domain.pmigration.EParticipantMigrationState;
import com.helger.phoss.smp.domain.servicegroup.ESMPServiceGroupColumn;
import com.helger.phoss.smp.domain.servicegroup.ESMPServiceGroupFilter;
import com.helger.phoss.smp.domain.servicegroup.ISMPServiceGroup;
import com.helger.phoss.smp.domain.servicegroup.ISMPServiceGroupCallback;
import com.helger.phoss.smp.domain.servicegroup.ISMPServiceGroupManager;
import com.helger.phoss.smp.domain.servicegroup.SMPServiceGroup;
import com.helger.phoss.smp.domain.sgprops.SGCustomPropertyList;
import com.helger.phoss.smp.exception.SMPInternalErrorException;
import com.helger.phoss.smp.exception.SMPNotFoundException;
import com.helger.phoss.smp.exception.SMPSMLException;
import com.helger.phoss.smp.exception.SMPServerException;
import com.helger.phoss.smp.smlhook.IRegistrationHook;
import com.helger.phoss.smp.smlhook.RegistrationHookException;
import com.helger.phoss.smp.smlhook.RegistrationHookFactory;
import com.helger.photon.audit.AuditHelper;

/**
 * A JDBC based implementation of the {@link ISMPServiceGroupManager} interface.
 *
 * @author Philip Helger
 * @since 5.3.0
 */
public final class SMPServiceGroupManagerJDBC extends AbstractJDBCEnabledManager implements ISMPServiceGroupManager
{
  private static final Logger LOGGER = LoggerFactory.getLogger (SMPServiceGroupManagerJDBC.class);
  private static final ESMPServiceGroupColumn [] COLUMNS = ESMPServiceGroupColumn.values ();

  private static final String CACHE_NAME = "phoss.smp.servicegroup";
  private static final Duration CACHE_TTL = Duration.ofSeconds (60);

  private final CallbackList <ISMPServiceGroupCallback> m_aCBs = new CallbackList <> ();
  private final String m_sTableNameSG;
  private final String m_sTableNameO;
  private final String m_sTableNameBC;
  private final String m_sTableNamePM;
  private ManualCache <String, SMPServiceGroup> m_aCache;

  /**
   * Constructor
   *
   * @param aDBExecSupplier
   *        The supplier for {@link DBExecutor} objects. May not be <code>null</code>.
   * @param sTableNamePrefix
   *        The table name prefix to be used. May not be <code>null</code>.
   */
  public SMPServiceGroupManagerJDBC (@NonNull final Supplier <? extends DBExecutor> aDBExecSupplier,
                                     @NonNull final String sTableNamePrefix)
  {
    super (aDBExecSupplier);
    ValueEnforcer.notNull (sTableNamePrefix, "TableNamePrefix");
    m_sTableNameSG = sTableNamePrefix + "smp_service_group";
    m_sTableNameO = sTableNamePrefix + "smp_ownership";
    m_sTableNameBC = sTableNamePrefix + "smp_bce";
    m_sTableNamePM = sTableNamePrefix + "smp_pmigration";
  }

  public boolean isCacheEnabled ()
  {
    return m_aCache != null;
  }

  public void setCacheEnabled (final boolean bEnabled)
  {
    if (bEnabled)
      m_aCache = ManualCache.<String, SMPServiceGroup> builder ()
                            .name (CACHE_NAME)
                            .expireAfterWrite (CACHE_TTL)
                            .evictionInterval (Duration.ofMinutes (1))
                            .build ();
    else
      m_aCache = null;
  }

  @NonNull
  @ReturnsMutableObject
  public CallbackList <ISMPServiceGroupCallback> serviceGroupCallbacks ()
  {
    return m_aCBs;
  }

  @Nullable
  private static String _getCustomPropertiesAsJsonString (@Nullable final SGCustomPropertyList aCustomProperties)
  {
    if (aCustomProperties == null || aCustomProperties.isEmpty ())
      return null;
    return aCustomProperties.getAsJson ().getAsJsonString ();
  }

  @Nullable
  private static SGCustomPropertyList _getCustomPropertiesFromJsonString (@Nullable final String sJson)
  {
    if (StringHelper.isEmpty (sJson))
      return null;
    final IJsonArray aJson = JsonReader.builder ().source (sJson).readAsArray ();
    if (aJson == null)
      return null;
    return SGCustomPropertyList.fromJson (aJson);
  }

  /**
   * Set the last modification date time of a single service group. This is meant to be called
   * inside an existing transaction of the provided executor, so that the change of the
   * participant and the update of the last modification are atomic. The value is stored as UTC
   * with {@link DBTimestampUTC}, so that it is independent of the time zone of the JVM.
   *
   * @param aExecutor
   *        The DB executor to use. May not be <code>null</code>.
   * @param sTableNameSG
   *        The full table name of the service group table. May not be <code>null</code>.
   * @param sParticipantIDScheme
   *        The participant identifier scheme. May not be <code>null</code>.
   * @param sParticipantIDValue
   *        The participant identifier value. May not be <code>null</code>.
   * @param aLastModDT
   *        The new last modification date time. May not be <code>null</code>.
   * @return The number of modified rows. 0 if the service group does not exist.
   */
  static long updateLastModification (@NonNull final DBExecutor aExecutor,
                                      @NonNull final String sTableNameSG,
                                      @NonNull final String sParticipantIDScheme,
                                      @NonNull final String sParticipantIDValue,
                                      @NonNull final OffsetDateTime aLastModDT)
  {
    return aExecutor.insertOrUpdateOrDelete ("UPDATE " +
                                             sTableNameSG +
                                             " SET lastmoddt=? WHERE businessIdentifierScheme=? AND businessIdentifier=?",
                                             new ConstantPreparedStatementDataProvider (DBTimestampUTC.of (aLastModDT),
                                                                                        sParticipantIDScheme,
                                                                                        sParticipantIDValue));
  }

  @NonNull
  private static SMPServiceGroup _createServiceGroup (@NonNull final String sOwnerID,
                                                      @NonNull final IParticipantIdentifier aParticipantID,
                                                      @Nullable final String sExtension,
                                                      @Nullable final String sCustomPropsJson,
                                                      @Nullable final OffsetDateTime aLastModDT)
  {
    final SMPServiceGroup ret = new SMPServiceGroup (sOwnerID,
                                                     aParticipantID,
                                                     sExtension,
                                                     _getCustomPropertiesFromJsonString (sCustomPropsJson));
    ret.setLastModificationDateTime (aLastModDT);
    return ret;
  }

  @NonNull
  public SMPServiceGroup createSMPServiceGroup (@NonNull @Nonempty final String sOwnerID,
                                                @NonNull final IParticipantIdentifier aParticipantID,
                                                @Nullable final String sExtension,
                                                @Nullable final SGCustomPropertyList aCustomProperties,
                                                final boolean bCreateInSML) throws SMPServerException
  {
    ValueEnforcer.notEmpty (sOwnerID, "OwnerID");
    ValueEnforcer.notNull (aParticipantID, "ParticipantID");
    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("createSMPServiceGroup (" +
                    sOwnerID +
                    ", " +
                    LogEscapeHelper.getEscaped (aParticipantID.getURIEncoded ()) +
                    ", " +
                    (StringHelper.isNotEmpty (sExtension) ? "with extension" : "without extension") +
                    ", " +
                    bCreateInSML +
                    ")");

    final MutableBoolean aCreatedSGHook = new MutableBoolean (false);
    final MutableBoolean aCreatedSGDB = new MutableBoolean (false);
    final IRegistrationHook aHook = RegistrationHookFactory.getInstance ();
    final Wrapper <Exception> aCaughtException = new Wrapper <> ();

    final OffsetDateTime aLastModDT = SMPMetaManager.getTimestampMgr ().getCurrentDateTimeUTC ();
    final DBExecutor aExecutor = newExecutor ();
    final ESuccess eSuccess = aExecutor.performInTransaction (() -> {
      // Check if the passed service group ID is already in use
      final SMPServiceGroup aDBServiceGroup = _getSMPServiceGroupOfID (aExecutor, aParticipantID);
      if (aDBServiceGroup != null)
        throw new IllegalStateException ("The service group with ID " +
                                         aParticipantID.getURIEncoded () +
                                         " already exists!");

      if (bCreateInSML)
      {
        // It's a new service group - Create in SML and remember that
        // Throws exception in case of an error
        aHook.createServiceGroup (aParticipantID);
        aCreatedSGHook.set (true);
      }

      // Did not exist. Create it.
      final String sCustomPropsJson = _getCustomPropertiesAsJsonString (aCustomProperties);
      if (aExecutor.insertOrUpdateOrDelete ("INSERT INTO " +
                                            m_sTableNameSG +
                                            " (businessIdentifierScheme, businessIdentifier, extension, customproperties, lastmoddt) VALUES (?, ?, ?, ?, ?)",
                                            new ConstantPreparedStatementDataProvider (aParticipantID.getScheme (),
                                                                                       aParticipantID.getValue (),
                                                                                       sExtension,
                                                                                       sCustomPropsJson,
                                                                                       DBTimestampUTC.of (aLastModDT))) > 0)
      {
        aCreatedSGDB.set (true);
        aExecutor.insertOrUpdateOrDelete ("INSERT INTO " +
                                          m_sTableNameO +
                                          " (businessIdentifierScheme, businessIdentifier, username) VALUES (?, ?, ?)",
                                          new ConstantPreparedStatementDataProvider (aParticipantID.getScheme (),
                                                                                     aParticipantID.getValue (),
                                                                                     sOwnerID));
      }
    }, aCaughtException::set);

    if (aCreatedSGHook.booleanValue () && !aCreatedSGDB.booleanValue ())
    {
      // Not created in the DB
      // Undo creation in SML again
      try
      {
        aHook.undoCreateServiceGroup (aParticipantID);
      }
      catch (final RegistrationHookException ex)
      {
        LOGGER.error ("Failed to undoCreateServiceGroup (" +
                      LogEscapeHelper.getEscaped (aParticipantID.getURIEncoded ()) +
                      ")", ex);
      }
    }

    if (eSuccess.isFailure () || aCaughtException.isSet () || !aCreatedSGDB.booleanValue ())
    {
      AuditHelper.onAuditCreateFailure (SMPServiceGroup.OT,
                                        aParticipantID.getURIEncoded (),
                                        sOwnerID,
                                        sExtension,
                                        Boolean.valueOf (bCreateInSML));

      // Propagate contained exception
      final Exception ex = aCaughtException.get ();
      if (ex instanceof SMPServerException)
        throw (SMPServerException) ex;
      // The DBExecutor wraps the original exception in an SQLException
      if (ex instanceof RegistrationHookException)
        throw new SMPSMLException ("Failed to create '" + aParticipantID.getURIEncoded () + "' in SML", ex);
      if (ex != null && ex.getCause () instanceof final RegistrationHookException aHookEx)
        throw new SMPSMLException ("Failed to create '" + aParticipantID.getURIEncoded () + "' in SML", aHookEx);
      throw new SMPInternalErrorException ("Error creating ServiceGroup '" + aParticipantID.getURIEncoded () + "'", ex);
    }

    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("createSMPServiceGroup succeeded");

    AuditHelper.onAuditCreateSuccess (SMPServiceGroup.OT,
                                      aParticipantID.getURIEncoded (),
                                      sOwnerID,
                                      sExtension,
                                      Boolean.valueOf (bCreateInSML));

    final SMPServiceGroup aServiceGroup = new SMPServiceGroup (sOwnerID, aParticipantID, sExtension, aCustomProperties);
    aServiceGroup.setLastModificationDateTime (aLastModDT);
    if (m_aCache != null)
      m_aCache.putInCache (aParticipantID.getURIEncoded (), aServiceGroup);

    m_aCBs.forEach (x -> x.onSMPServiceGroupCreated (aServiceGroup, bCreateInSML));
    return aServiceGroup;
  }

  @NonNull
  public EChange updateSMPServiceGroup (@NonNull final IParticipantIdentifier aParticipantID,
                                        @NonNull @Nonempty final String sNewOwnerID,
                                        @Nullable final String sNewExtension,
                                        @Nullable final SGCustomPropertyList aNewCustomProperties) throws SMPServerException
  {
    ValueEnforcer.notNull (aParticipantID, "ParticipantID");
    ValueEnforcer.notEmpty (sNewOwnerID, "NewOwnerID");
    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("updateSMPServiceGroup (" +
                    LogEscapeHelper.getEscaped (aParticipantID.getURIEncoded ()) +
                    ", " +
                    sNewOwnerID +
                    ", " +
                    (StringHelper.isNotEmpty (sNewExtension) ? "with extension" : "without extension") +
                    ")");

    final Wrapper <EChange> aWrappedChange = new Wrapper <> (EChange.UNCHANGED);
    final Wrapper <Exception> aCaughtException = new Wrapper <> ();

    // Compare against the current state of the DB and not against a cached
    // version that may be outdated
    if (m_aCache != null)
      m_aCache.removeFromCache (aParticipantID.getURIEncoded ());

    final DBExecutor aExecutor = newExecutor ();
    final ESuccess eSuccess = aExecutor.performInTransaction (() -> {
      // Check if the passed service group ID is already in use
      final SMPServiceGroup aDBServiceGroup = _getSMPServiceGroupOfID (aExecutor, aParticipantID);
      if (aDBServiceGroup == null)
        throw new SMPNotFoundException ("The service group with ID " +
                                        aParticipantID.getURIEncoded () +
                                        " does not exist!");

      if (!EqualsHelper.equals (sNewOwnerID, aDBServiceGroup.getOwnerID ()))
      {
        // Update ownership
        final long nCount = aExecutor.insertOrUpdateOrDelete ("UPDATE " +
                                                              m_sTableNameO +
                                                              " SET username=? WHERE businessIdentifierScheme=? AND businessIdentifier=?",
                                                              new ConstantPreparedStatementDataProvider (sNewOwnerID,
                                                                                                         aDBServiceGroup.getParticipantIdentifier ()
                                                                                                                        .getScheme (),
                                                                                                         aDBServiceGroup.getParticipantIdentifier ()
                                                                                                                        .getValue ()));
        if (nCount != 1)
          throw new IllegalStateException ("Failed to update the ownership username to '" + sNewOwnerID + "'");
        aWrappedChange.set (EChange.CHANGED);
      }

      if (!EqualsHelper.equals (sNewExtension, aDBServiceGroup.getExtensions ().getExtensionsAsJsonString ()))
      {
        // Update extension
        final long nCount = aExecutor.insertOrUpdateOrDelete ("UPDATE " +
                                                              m_sTableNameSG +
                                                              " SET extension=? WHERE businessIdentifierScheme=? AND businessIdentifier=?",
                                                              new ConstantPreparedStatementDataProvider (sNewExtension,
                                                                                                         aDBServiceGroup.getParticipantIdentifier ()
                                                                                                                        .getScheme (),
                                                                                                         aDBServiceGroup.getParticipantIdentifier ()
                                                                                                                        .getValue ()));
        if (nCount != 1)
          throw new IllegalStateException ("Failed to update the service_group extension to '" + sNewExtension + "'");
        aWrappedChange.set (EChange.CHANGED);
      }

      final String sNewCustomPropsJson = _getCustomPropertiesAsJsonString (aNewCustomProperties);
      final String sOldCustomPropsJson = _getCustomPropertiesAsJsonString (aDBServiceGroup.getCustomProperties ());
      if (!EqualsHelper.equals (sNewCustomPropsJson, sOldCustomPropsJson))
      {
        // Update custom properties
        final long nCount = aExecutor.insertOrUpdateOrDelete ("UPDATE " +
                                                              m_sTableNameSG +
                                                              " SET customproperties=? WHERE businessIdentifierScheme=? AND businessIdentifier=?",
                                                              new ConstantPreparedStatementDataProvider (sNewCustomPropsJson,
                                                                                                         aDBServiceGroup.getParticipantIdentifier ()
                                                                                                                        .getScheme (),
                                                                                                         aDBServiceGroup.getParticipantIdentifier ()
                                                                                                                        .getValue ()));
        if (nCount != 1)
          throw new IllegalStateException ("Failed to update the service_group customproperties");
        aWrappedChange.set (EChange.CHANGED);
      }

      if (aWrappedChange.get ().isChanged ())
        updateLastModification (aExecutor,
                                m_sTableNameSG,
                                aParticipantID.getScheme (),
                                aParticipantID.getValue (),
                                SMPMetaManager.getTimestampMgr ().getCurrentDateTimeUTC ());
    }, aCaughtException::set);

    // The read inside the transaction put the old version into the cache
    if (m_aCache != null)
      m_aCache.removeFromCache (aParticipantID.getURIEncoded ());

    if (eSuccess.isFailure () || aCaughtException.isSet ())
    {
      AuditHelper.onAuditModifyFailure (SMPServiceGroup.OT,
                                        "set-all",
                                        aParticipantID.getURIEncoded (),
                                        sNewOwnerID,
                                        sNewExtension);

      final Exception ex = aCaughtException.get ();
      if (ex instanceof SMPServerException)
        throw (SMPServerException) ex;
      throw new SMPInternalErrorException ("Failed to update ServiceGroup '" + aParticipantID.getURIEncoded () + "'",
                                           ex);
    }

    final EChange eChange = aWrappedChange.get ();
    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("updateSMPServiceGroup succeeded. Change=" + eChange.isChanged ());

    AuditHelper.onAuditModifySuccess (SMPServiceGroup.OT,
                                      "set-all",
                                      aParticipantID.getURIEncoded (),
                                      sNewOwnerID,
                                      sNewExtension);

    // Callback only if something changed
    if (eChange.isChanged ())
      m_aCBs.forEach (x -> x.onSMPServiceGroupUpdated (aParticipantID));

    return eChange;
  }

  @NonNull
  public EChange deleteSMPServiceGroup (@NonNull final IParticipantIdentifier aParticipantID,
                                        final boolean bDeleteInSML) throws SMPServerException
  {
    ValueEnforcer.notNull (aParticipantID, "ParticipantID");
    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("deleteSMPServiceGroup (" + LogEscapeHelper.getEscaped (aParticipantID.getURIEncoded ()) + ")");

    final IRegistrationHook aHook = RegistrationHookFactory.getInstance ();
    final MutableBoolean aDeletedServiceGroupInSML = new MutableBoolean (false);
    final Wrapper <EChange> aWrappedChange = new Wrapper <> (EChange.UNCHANGED);
    final Wrapper <Exception> aCaughtException = new Wrapper <> ();

    final DBExecutor aExecutor = newExecutor ();
    final ESuccess eSuccess = aExecutor.performInTransaction (() -> {
      // Check if the passed service group ID is already in use
      final SMPServiceGroup aDBServiceGroup = _getSMPServiceGroupOfID (aExecutor, aParticipantID);
      if (aDBServiceGroup == null)
        throw new SMPNotFoundException ("The service group with ID " +
                                        aParticipantID.getURIEncoded () +
                                        " does not exist!");

      if (bDeleteInSML)
      {
        // Delete in SML - and remember that
        // throws exception in case of error
        aHook.deleteServiceGroup (aParticipantID);
        aDeletedServiceGroupInSML.set (true);
      }

      final long nCount = aExecutor.insertOrUpdateOrDelete ("DELETE FROM " +
                                                            m_sTableNameSG +
                                                            " WHERE businessIdentifierScheme=? AND businessIdentifier=?",
                                                            new ConstantPreparedStatementDataProvider (aParticipantID.getScheme (),
                                                                                                       aParticipantID.getValue ()));
      if (nCount != 1)
        throw new IllegalStateException ("Failed to delete service group");
      aWrappedChange.set (EChange.CHANGED);
    }, aCaughtException::set);

    if (eSuccess.isFailure ())
    {
      // Error writing to the DB
      if (bDeleteInSML && aDeletedServiceGroupInSML.booleanValue ())
      {
        // Undo deletion in SML!
        try
        {
          aHook.undoDeleteServiceGroup (aParticipantID);
        }
        catch (final RegistrationHookException ex)
        {
          LOGGER.error ("Failed to undoDeleteServiceGroup (" +
                        LogEscapeHelper.getEscaped (aParticipantID.getURIEncoded ()) +
                        ")", ex);
        }
      }
    }

    if (aCaughtException.isSet ())
    {
      AuditHelper.onAuditDeleteFailure (SMPServiceGroup.OT, aParticipantID.getURIEncoded (), "database-error");

      final Exception ex = aCaughtException.get ();
      if (ex instanceof SMPServerException)
        throw (SMPServerException) ex;
      // The DBExecutor wraps the original exception in an SQLException
      if (ex instanceof RegistrationHookException)
        throw new SMPSMLException ("Failed to delete '" + aParticipantID.getURIEncoded () + "' in SML", ex);
      if (ex != null && ex.getCause () instanceof final RegistrationHookException aHookEx)
        throw new SMPSMLException ("Failed to delete '" + aParticipantID.getURIEncoded () + "' in SML", aHookEx);
      throw new SMPInternalErrorException ("Failed to delete ServiceGroup '" + aParticipantID.getURIEncoded () + "'",
                                           ex);
    }

    final EChange eChange = aWrappedChange.get ();
    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("deleteSMPServiceGroup succeeded. Change=" + eChange.isChanged ());

    if (eChange.isChanged ())
    {
      AuditHelper.onAuditDeleteSuccess (SMPServiceGroup.OT, aParticipantID.getURIEncoded ());

      if (m_aCache != null)
        m_aCache.removeFromCache (aParticipantID.getURIEncoded ());
      m_aCBs.forEach (x -> x.onSMPServiceGroupDeleted (aParticipantID, bDeleteInSML));
    }

    return eChange;
  }

  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <ISMPServiceGroup> getAllSMPServiceGroups ()
  {
    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("getAllSMPServiceGroups()");

    return _getAllSMPServiceGroups (null);
  }

  @NonNull
  @ReturnsMutableCopy
  @Override
  public ICommonsList <ISMPServiceGroup> getAllSMPServiceGroups (@NonNull final IPagingSpec aPagingSpec,
                                                                 @Nullable final String sSearchText)
  {
    return getAllSMPServiceGroups (ESMPServiceGroupFilter.ALL, aPagingSpec, sSearchText);
  }

  @Override
  public long getSMPServiceGroupCount (@Nullable final String sSearchText)
  {
    return getSMPServiceGroupCount (ESMPServiceGroupFilter.ALL, sSearchText);
  }

  /**
   * @return The SQL expression that creates the URI encoded participant identifier of the Service
   *         Group table alias "sg". Never <code>null</code>.
   */
  @NonNull
  private static String _getServiceGroupPIDSQL ()
  {
    return SMPJDBCQueryHelper.getStringConcat ("sg.businessIdentifierScheme",
                                               "'" + CIdentifier.URL_SCHEME_VALUE_SEPARATOR + "'",
                                               "sg.businessIdentifier");
  }

  /**
   * Create the SQL condition that applies the provided filter to the Service Group query. The
   * filters are resolved with a <code>NOT EXISTS</code> sub select, so that no additional query is
   * necessary and the database can use its indexes.
   *
   * @param eFilter
   *        The filter to be applied. May not be <code>null</code>.
   * @param aParams
   *        The list to which the prepared statement parameters of the created condition are added.
   *        May not be <code>null</code>.
   * @return The SQL condition, starting with " AND ". Never <code>null</code> but empty if no
   *         filtering is needed.
   */
  @NonNull
  private String _getFilterClause (@NonNull final ESMPServiceGroupFilter eFilter,
                                   @NonNull final ICommonsList <Object> aParams)
  {
    switch (eFilter)
    {
      case ALL ->
      {
        // Nothing to filter - see below
      }
      case NO_BUSINESS_CARD ->
      {
        return " AND NOT EXISTS (SELECT 1 FROM " +
               m_sTableNameBC +
               " bc WHERE bc.pid=" +
               _getServiceGroupPIDSQL () +
               ")";
      }
      case NO_BLOCKING_MIGRATION ->
      {
        // All states that prevent a new migration
        final ICommonsList <EParticipantMigrationState> aStates = new CommonsArrayList <> ();
        for (final EParticipantMigrationState eState : EParticipantMigrationState.values ())
          if (eState.preventsNewMigration ())
            aStates.add (eState);
        if (aStates.isNotEmpty ())
        {
          aParams.add (EParticipantMigrationDirection.OUTBOUND.getID ());
          for (final EParticipantMigrationState eState : aStates)
            aParams.add (eState.getID ());

          return " AND NOT EXISTS (SELECT 1 FROM " +
                 m_sTableNamePM +
                 " pm WHERE pm.pid=" +
                 _getServiceGroupPIDSQL () +
                 " AND pm.direction=? AND pm.state IN (" +
                 String.join (",", Collections.nCopies (aStates.size (), "?")) +
                 "))";
        }
        // No state prevents a new migration - so nothing to filter
      }
    }
    return "";
  }

  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <ISMPServiceGroup> getAllSMPServiceGroups (@NonNull final ESMPServiceGroupFilter eFilter,
                                                                 @NonNull final IPagingSpec aPagingSpec,
                                                                 @Nullable final String sSearchText)
  {
    ValueEnforcer.notNull (eFilter, "Filter");
    ValueEnforcer.notNull (aPagingSpec, "PagingSpec");

    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("getAllSMPServiceGroups(" +
                    eFilter +
                    ", " +
                    aPagingSpec +
                    ", " +
                    LogEscapeHelper.getEscaped (sSearchText) +
                    ")");

    if (aPagingSpec.isEmptyPage ())
      return new CommonsArrayList <> ();

    final DBSearchCondition aSearch = DBTableColumnHelper.createSearchCondition (COLUMNS, sSearchText);
    final ICommonsList <Object> aParams = aSearch.getAllParams ();
    final String sFilterClause = _getFilterClause (eFilter, aParams);
    return _getAllSMPServiceGroups ((aSearch.isEmpty () ? "" : " AND " + aSearch.getSQL ()) +
                                    sFilterClause +
                                    SMPJDBCQueryHelper.getOrderByAndPagingClause (COLUMNS, aPagingSpec),
                                    aParams);
  }

  public long getSMPServiceGroupCount (@NonNull final ESMPServiceGroupFilter eFilter,
                                       @Nullable final String sSearchText)
  {
    ValueEnforcer.notNull (eFilter, "Filter");

    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("getSMPServiceGroupCount(" + eFilter + ", " + LogEscapeHelper.getEscaped (sSearchText) + ")");

    final DBSearchCondition aSearch = DBTableColumnHelper.createSearchCondition (COLUMNS, sSearchText);
    final ICommonsList <Object> aParams = aSearch.getAllParams ();
    final String sFilterClause = _getFilterClause (eFilter, aParams);
    if (aSearch.isEmpty () && sFilterClause.isEmpty ())
      return getSMPServiceGroupCount ();

    // Use the same FROM and JOIN as the list query, so that all searchable columns are available
    return newExecutor ().queryCount ("SELECT COUNT(*)" +
                                      " FROM " +
                                      m_sTableNameSG +
                                      " sg, " +
                                      m_sTableNameO +
                                      " so" +
                                      " WHERE so.businessIdentifierScheme=sg.businessIdentifierScheme AND so.businessIdentifier=sg.businessIdentifier" +
                                      (aSearch.isEmpty () ? "" : " AND " + aSearch.getSQL ()) +
                                      sFilterClause,
                                      new ConstantPreparedStatementDataProvider (aParams));
  }

  public boolean containsAnySMPServiceGroup ()
  {
    // Note: queryCount returns -1 both for an empty result and for a failed query, so a statement
    // that is not valid for the configured database silently reads as "no Service Group at all"
    return newExecutor ().queryCount (SMPJDBCQueryHelper.getExistsAnyRow (m_sTableNameSG)) > 0;
  }

  public boolean containsAnySMPServiceGroup (@NonNull final ESMPServiceGroupFilter eFilter)
  {
    ValueEnforcer.notNull (eFilter, "Filter");

    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("containsAnySMPServiceGroup(" + eFilter + ")");

    if (eFilter.isAll ())
      return containsAnySMPServiceGroup ();

    // Only the first matching row is of interest
    return getAllSMPServiceGroups (eFilter, new PagingSpec (0, 1), null).isNotEmpty ();
  }

  @NonNull
  @ReturnsMutableCopy
  private ICommonsList <ISMPServiceGroup> _getAllSMPServiceGroups (@Nullable final String sSuffix)
  {
    return _getAllSMPServiceGroups (sSuffix, null);
  }

  @NonNull
  @ReturnsMutableCopy
  private ICommonsList <ISMPServiceGroup> _getAllSMPServiceGroups (@Nullable final String sSuffix,
                                                                   @Nullable final ICommonsList <Object> aParams)
  {
    final String sSQL = "SELECT sg.businessIdentifierScheme, sg.businessIdentifier, sg.extension, so.username, sg.customproperties, sg.lastmoddt" +
                        " FROM " +
                        m_sTableNameSG +
                        " sg, " +
                        m_sTableNameO +
                        " so" +
                        " WHERE so.businessIdentifierScheme=sg.businessIdentifierScheme AND so.businessIdentifier=sg.businessIdentifier" +
                        (sSuffix == null ? "" : sSuffix);
    final ICommonsList <DBResultRow> aDBResult = aParams == null || aParams.isEmpty () ? newExecutor ().queryAll (sSQL)
                                                                                       : newExecutor ().queryAll (sSQL,
                                                                                                                  new ConstantPreparedStatementDataProvider (aParams));

    final ICommonsList <ISMPServiceGroup> ret = new CommonsArrayList <> ();
    if (aDBResult != null)
      for (final DBResultRow aRow : aDBResult)
        ret.add (_createServiceGroup (aRow.getAsString (3),
                                      new SimpleParticipantIdentifier (aRow.getAsString (0), aRow.getAsString (1)),
                                      aRow.getAsString (2),
                                      aRow.getAsString (4),
                                      aRow.getAsOffsetDateTimeUTC (5)));
    return ret;
  }

  @NonNull
  @ReturnsMutableCopy
  public ICommonsSet <String> getAllSMPServiceGroupIDs ()
  {
    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("getAllSMPServiceGroupIDs()");

    final ICommonsList <DBResultRow> aDBResult = newExecutor ().queryAll ("SELECT sg.businessIdentifierScheme, sg.businessIdentifier" +
                                                                          " FROM " +
                                                                          m_sTableNameSG +
                                                                          " sg");

    final ICommonsSet <String> ret = new CommonsHashSet <> ();
    if (aDBResult != null)
      for (final DBResultRow aRow : aDBResult)
        ret.add (CIdentifier.getURIEncoded (aRow.getAsString (0), aRow.getAsString (1)));
    return ret;
  }

  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <ISMPServiceGroup> getAllSMPServiceGroupsOfOwner (@NonNull final String sOwnerID)
  {
    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("getAllSMPServiceGroupsOfOwner(" + sOwnerID + ")");

    final ICommonsList <DBResultRow> aDBResult = newExecutor ().queryAll ("SELECT sg.businessIdentifierScheme, sg.businessIdentifier, sg.extension, sg.customproperties, sg.lastmoddt" +
                                                                          " FROM " +
                                                                          m_sTableNameSG +
                                                                          " sg, " +
                                                                          m_sTableNameO +
                                                                          " so" +
                                                                          " WHERE so.username=?" +
                                                                          " AND so.businessIdentifierScheme=sg.businessIdentifierScheme AND so.businessIdentifier=sg.businessIdentifier",
                                                                          new ConstantPreparedStatementDataProvider (sOwnerID));

    final ICommonsList <ISMPServiceGroup> ret = new CommonsArrayList <> ();
    if (aDBResult != null)
      for (final DBResultRow aRow : aDBResult)
        ret.add (_createServiceGroup (sOwnerID,
                                      new SimpleParticipantIdentifier (aRow.getAsString (0), aRow.getAsString (1)),
                                      aRow.getAsString (2),
                                      aRow.getAsString (3),
                                      aRow.getAsOffsetDateTimeUTC (4)));
    return ret;
  }

  @Nonnegative
  public long getSMPServiceGroupCountOfOwner (@NonNull final String sOwnerID)
  {
    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("getSMPServiceGroupCountOfOwner(" + sOwnerID + ")");

    return newExecutor ().queryCount ("SELECT COUNT(sg.businessIdentifier)" +
                                      " FROM " +
                                      m_sTableNameSG +
                                      " sg, " +
                                      m_sTableNameO +
                                      " so" +
                                      " WHERE so.username=?" +
                                      " AND so.businessIdentifierScheme=sg.businessIdentifierScheme AND so.businessIdentifier=sg.businessIdentifier",
                                      new ConstantPreparedStatementDataProvider (sOwnerID));
  }

  @Nullable
  private SMPServiceGroup _getSMPServiceGroupOfID (@NonNull final DBExecutor aDBExecutor,
                                                   @Nullable final IParticipantIdentifier aParticipantID)
  {
    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("getSMPServiceGroupOfID(" +
                    (aParticipantID == null ? "null" : LogEscapeHelper.getEscaped (aParticipantID.getURIEncoded ())) +
                    ")");

    if (aParticipantID == null)
      return null;

    // Use cache
    SMPServiceGroup ret = m_aCache == null ? null : m_aCache.getFromCache (aParticipantID.getURIEncoded ());
    if (ret != null)
      return ret;

    // Not in cache
    final Wrapper <DBResultRow> aResult = new Wrapper <> ();
    aDBExecutor.querySingle ("SELECT sg.extension, so.username, sg.customproperties, sg.lastmoddt" +
                             " FROM " +
                             m_sTableNameSG +
                             " sg, " +
                             m_sTableNameO +
                             " so" +
                             " WHERE sg.businessIdentifierScheme=? AND sg.businessIdentifier=?" +
                             " AND so.businessIdentifierScheme=sg.businessIdentifierScheme AND so.businessIdentifier=sg.businessIdentifier",
                             new ConstantPreparedStatementDataProvider (aParticipantID.getScheme (),
                                                                        aParticipantID.getValue ()),
                             aResult::set);
    if (aResult.isNotSet ())
      return null;

    ret = _createServiceGroup (aResult.get ().getAsString (1),
                               aParticipantID,
                               aResult.get ().getAsString (0),
                               aResult.get ().getAsString (2),
                               aResult.get ().getAsOffsetDateTimeUTC (3));
    if (m_aCache != null)
      m_aCache.putInCache (aParticipantID.getURIEncoded (), ret);
    return ret;
  }

  @Nullable
  public SMPServiceGroup getSMPServiceGroupOfID (@Nullable final IParticipantIdentifier aParticipantID)
  {
    return _getSMPServiceGroupOfID (newExecutor (), aParticipantID);
  }

  @NonNull
  public EChange updateSMPServiceGroupLastModification (@NonNull final IParticipantIdentifier aParticipantID)
  {
    ValueEnforcer.notNull (aParticipantID, "ParticipantID");
    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("updateSMPServiceGroupLastModification (" +
                    LogEscapeHelper.getEscaped (aParticipantID.getURIEncoded ()) +
                    ")");

    final long nCount = updateLastModification (newExecutor (),
                                                m_sTableNameSG,
                                                aParticipantID.getScheme (),
                                                aParticipantID.getValue (),
                                                SMPMetaManager.getTimestampMgr ().getCurrentDateTimeUTC ());
    if (m_aCache != null)
      m_aCache.removeFromCache (aParticipantID.getURIEncoded ());
    return EChange.valueOf (nCount > 0);
  }

  /**
   * {@inheritDoc}<br>
   * This implementation always queries the database, because the cached service groups are not
   * updated if a service information or a redirect of them changes.
   */
  @Override
  @Nullable
  public IHasLastModificationOffsetDateTime getSMPServiceGroupLastModification (@Nullable final IParticipantIdentifier aParticipantID)
  {
    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("getSMPServiceGroupLastModification(" +
                    (aParticipantID == null ? "null" : LogEscapeHelper.getEscaped (aParticipantID.getURIEncoded ())) +
                    ")");

    if (aParticipantID == null)
      return null;

    final Wrapper <DBResultRow> aResult = new Wrapper <> ();
    newExecutor ().querySingle ("SELECT lastmoddt FROM " +
                                m_sTableNameSG +
                                " WHERE businessIdentifierScheme=? AND businessIdentifier=?",
                                new ConstantPreparedStatementDataProvider (aParticipantID.getScheme (),
                                                                           aParticipantID.getValue ()),
                                aResult::set);
    if (aResult.isNotSet ())
      return null;

    final OffsetDateTime aLastModDT = aResult.get ().getAsOffsetDateTimeUTC (0);
    return () -> aLastModDT;
  }

  public boolean containsSMPServiceGroupWithID (@Nullable final IParticipantIdentifier aParticipantID)
  {
    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("containsSMPServiceGroupWithID(" +
                    (aParticipantID == null ? "null" : LogEscapeHelper.getEscaped (aParticipantID.getURIEncoded ())) +
                    ")");

    if (aParticipantID == null)
      return false;

    // Cache check first
    if (m_aCache != null && m_aCache.isInCache (aParticipantID.getURIEncoded ()))
      return true;

    return 1 == newExecutor ().queryCount ("SELECT COUNT(*) FROM " +
                                           m_sTableNameSG +
                                           " WHERE businessIdentifierScheme=? AND businessIdentifier=?",
                                           new ConstantPreparedStatementDataProvider (aParticipantID.getScheme (),
                                                                                      aParticipantID.getValue ()));
  }

  @CheckForSigned
  public long getSMPServiceGroupCount ()
  {
    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("getSMPServiceGroupCount()");

    return newExecutor ().queryCount ("SELECT COUNT(*) FROM " + m_sTableNameSG);
  }
}
