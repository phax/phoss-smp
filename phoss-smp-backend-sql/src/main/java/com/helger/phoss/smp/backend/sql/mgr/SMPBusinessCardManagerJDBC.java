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

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.Nonnegative;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.annotation.style.ReturnsMutableObject;
import com.helger.base.callback.CallbackList;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.log.LogEscapeHelper;
import com.helger.base.numeric.mutable.MutableBoolean;
import com.helger.base.state.EChange;
import com.helger.base.state.EContinue;
import com.helger.base.state.ESuccess;
import com.helger.base.string.StringHelper;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.CommonsHashMap;
import com.helger.collection.commons.CommonsHashSet;
import com.helger.collection.commons.ICommonsList;
import com.helger.collection.commons.ICommonsMap;
import com.helger.collection.commons.ICommonsSet;
import com.helger.collection.paging.IPagingSpec;
import com.helger.collection.paging.TableColumnHelper;
import com.helger.db.api.paging.DBSearchCondition;
import com.helger.db.api.paging.DBTableColumnHelper;
import com.helger.db.jdbc.callback.ConstantPreparedStatementDataProvider;
import com.helger.db.jdbc.executor.DBExecutor;
import com.helger.db.jdbc.executor.DBResultRow;
import com.helger.db.jdbc.mgr.AbstractJDBCEnabledManager;
import com.helger.json.IJson;
import com.helger.json.IJsonArray;
import com.helger.json.IJsonObject;
import com.helger.json.JsonArray;
import com.helger.json.JsonObject;
import com.helger.json.serialize.IJsonWriterSettings;
import com.helger.json.serialize.JsonReader;
import com.helger.json.serialize.JsonWriterSettings;
import com.helger.peppolid.IParticipantIdentifier;
import com.helger.peppolid.factory.IIdentifierFactory;
import com.helger.phoss.smp.backend.sql.SMPJDBCQueryHelper;
import com.helger.phoss.smp.domain.SMPMetaManager;
import com.helger.phoss.smp.domain.businesscard.ESMPBusinessCardColumn;
import com.helger.phoss.smp.domain.businesscard.ISMPBusinessCard;
import com.helger.phoss.smp.domain.businesscard.ISMPBusinessCardCallback;
import com.helger.phoss.smp.domain.businesscard.ISMPBusinessCardManager;
import com.helger.phoss.smp.domain.businesscard.SMPBusinessCard;
import com.helger.phoss.smp.domain.businesscard.SMPBusinessCardContact;
import com.helger.phoss.smp.domain.businesscard.SMPBusinessCardEntity;
import com.helger.phoss.smp.domain.businesscard.SMPBusinessCardIdentifier;
import com.helger.phoss.smp.domain.businesscard.SMPBusinessCardName;
import com.helger.photon.audit.AuditHelper;

/**
 * A JDBC based implementation of the {@link ISMPBusinessCardManager} interface.
 *
 * @author Philip Helger
 * @since 9.2.4
 */
public final class SMPBusinessCardManagerJDBC extends AbstractJDBCEnabledManager implements ISMPBusinessCardManager
{
  private static final Logger LOGGER = LoggerFactory.getLogger (SMPBusinessCardManagerJDBC.class);
  private static final ESMPBusinessCardColumn [] COLUMNS = ESMPBusinessCardColumn.values ();

  // Create with as minimal output as possible
  private static final IJsonWriterSettings JWS = JsonWriterSettings.DEFAULT_SETTINGS;

  private final String m_sTableName;
  private final CallbackList <ISMPBusinessCardCallback> m_aCBs = new CallbackList <> ();

  /**
   * Constructor
   *
   * @param aDBExecSupplier
   *        The supplier for {@link DBExecutor} objects. May not be <code>null</code>.
   * @param sTableNamePrefix
   *        The table name prefix to be used. May not be <code>null</code>.
   */
  public SMPBusinessCardManagerJDBC (@NonNull final Supplier <? extends DBExecutor> aDBExecSupplier,
                                     @NonNull final String sTableNamePrefix)
  {
    super (aDBExecSupplier);
    ValueEnforcer.notNull (sTableNamePrefix, "TableNamePrefix");
    m_sTableName = sTableNamePrefix + "smp_bce";
  }

  @NonNull
  @ReturnsMutableObject
  public CallbackList <ISMPBusinessCardCallback> bcCallbacks ()
  {
    return m_aCBs;
  }

  @NonNull
  public static IJson getBCIAsJson (@Nullable final List <SMPBusinessCardIdentifier> aIDs)
  {
    final JsonArray ret = new JsonArray ();
    if (aIDs != null)
      for (final SMPBusinessCardIdentifier aID : aIDs)
        ret.add (new JsonObject ().add ("id", aID.getID ())
                                  .add ("scheme", aID.getScheme ())
                                  .add ("value", aID.getValue ()));
    return ret;
  }

  @NonNull
  public static ICommonsList <SMPBusinessCardIdentifier> getJsonAsBCI (@Nullable final String sJson)
  {
    final ICommonsList <SMPBusinessCardIdentifier> ret = new CommonsArrayList <> ();
    final IJson aJson = sJson == null ? null : JsonReader.readFromString (sJson);
    if (aJson != null && aJson.isArray ())
      for (final IJson aItem : aJson.getAsArray ())
      {
        final IJsonObject aItemObject = aItem.getAsObject ();
        final SMPBusinessCardIdentifier aBCI = new SMPBusinessCardIdentifier (aItemObject.getAsString ("id"),
                                                                              aItemObject.getAsString ("scheme"),
                                                                              aItemObject.getAsString ("value"));
        ret.add (aBCI);
      }
    return ret;
  }

  @NonNull
  public static IJson getStringAsJson (@Nullable final Iterable <String> aIDs)
  {
    return new JsonArray ().addAll (aIDs);
  }

  @NonNull
  public static ICommonsList <String> getJsonAsString (@Nullable final String sJson)
  {
    final ICommonsList <String> ret = new CommonsArrayList <> ();
    final IJson aJson = sJson == null ? null : JsonReader.readFromString (sJson);
    if (aJson != null && aJson.isArray ())
      for (final IJson aItem : aJson.getAsArray ())
      {
        final String sValue = aItem.getAsValue ().getAsString ();
        ret.add (sValue);
      }
    return ret;
  }

  @NonNull
  public static IJson getBCCAsJson (@Nullable final Iterable <SMPBusinessCardContact> aIDs)
  {
    final JsonArray ret = new JsonArray ();
    if (aIDs != null)
      for (final SMPBusinessCardContact aID : aIDs)
        ret.add (new JsonObject ().add ("id", aID.getID ())
                                  .add ("type", aID.getType ())
                                  .add ("name", aID.getName ())
                                  .add ("phone", aID.getPhoneNumber ())
                                  .add ("email", aID.getEmail ()));
    return ret;
  }

  @NonNull
  public static ICommonsList <SMPBusinessCardContact> getJsonAsBCC (@Nullable final String sJson)
  {
    final ICommonsList <SMPBusinessCardContact> ret = new CommonsArrayList <> ();
    final IJson aJson = sJson == null ? null : JsonReader.readFromString (sJson);
    if (aJson != null && aJson.isArray ())
      for (final IJson aItem : aJson.getAsArray ())
      {
        final IJsonObject aItemObject = aItem.getAsObject ();
        final SMPBusinessCardContact aBCC = new SMPBusinessCardContact (aItemObject.getAsString ("id"),
                                                                        aItemObject.getAsString ("type"),
                                                                        aItemObject.getAsString ("name"),
                                                                        aItemObject.getAsString ("phone"),
                                                                        aItemObject.getAsString ("email"));
        ret.add (aBCC);
      }
    return ret;
  }

  @Nullable
  public ISMPBusinessCard createOrUpdateSMPBusinessCard (@NonNull final IParticipantIdentifier aParticipantID,
                                                         @NonNull final Collection <SMPBusinessCardEntity> aEntities,
                                                         final boolean bSyncToDirectory)
  {
    ValueEnforcer.notNull (aParticipantID, "ParticipantID");
    ValueEnforcer.notNull (aEntities, "Entities");

    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("createOrUpdateSMPBusinessCard (" +
                    LogEscapeHelper.getEscaped (aParticipantID.getURIEncoded ()) +
                    ", " +
                    aEntities.size () +
                    " entities" +
                    ")");

    final MutableBoolean aUpdated = new MutableBoolean (false);
    final DBExecutor aExecutor = newExecutor ();
    final ESuccess eSucces = aExecutor.performInTransaction (() -> {
      // Delete all existing entities
      // On MySQL and MariaDB (InnoDB, REPEATABLE READ) a DELETE that matches no row locks the gap in
      // the index, and parallel INSERTs into the same gap deadlock (issue #600). Therefore the
      // existing rows are read without locking first, and only these rows are deleted by their
      // primary key.
      final String sPID = aParticipantID.getURIEncoded ();
      long nDeleted = 0;
      final ICommonsList <DBResultRow> aExistingRows = aExecutor.queryAll ("SELECT id FROM " +
                                                                           m_sTableName +
                                                                           " WHERE pid=?",
                                                                           new ConstantPreparedStatementDataProvider (sPID));
      if (aExistingRows != null)
        for (final DBResultRow aRow : aExistingRows)
          nDeleted += aExecutor.insertOrUpdateOrDelete ("DELETE FROM " + m_sTableName + " WHERE id=?",
                                                        new ConstantPreparedStatementDataProvider (aRow.getAsString (0)));
      if (nDeleted > 0)
      {
        aUpdated.set (true);
        if (LOGGER.isDebugEnabled ())
          LOGGER.info ("Deleted " + nDeleted + " existing DBBusinessCardEntity rows");
      }

      for (final SMPBusinessCardEntity aEntity : aEntities)
      {
        // Single name only
        final String sName;
        final String sNames;
        if (aEntity.isSingleNameWithoutLanguage ())
        {
          sName = aEntity.names ().getFirstOrNull ().getName ();
          sNames = null;
        }
        else
        {
          sName = null;
          sNames = aEntity.getNamesAsJson ().getAsJsonString ();
        }
        aExecutor.insertOrUpdateOrDelete ("INSERT INTO " +
                                          m_sTableName +
                                          " (id, pid, name, names, country, geoinfo, identifiers, websites, contacts, addon, regdate)" +
                                          " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                                          new ConstantPreparedStatementDataProvider (aEntity.getID (),
                                                                                     sPID,
                                                                                     sName,
                                                                                     sNames,
                                                                                     aEntity.getCountryCode (),
                                                                                     aEntity.getGeographicalInformation (),
                                                                                     getBCIAsJson (aEntity.identifiers ()).getAsJsonString (JWS),
                                                                                     getStringAsJson (aEntity.websiteURIs ()).getAsJsonString (JWS),
                                                                                     getBCCAsJson (aEntity.contacts ()).getAsJsonString (JWS),
                                                                                     aEntity.getAdditionalInformation (),
                                                                                     aEntity.getRegistrationDate ()));
      }
    });
    if (eSucces.isFailure ())
    {
      if (aUpdated.booleanValue ())
        AuditHelper.onAuditModifyFailure (SMPBusinessCard.OT, "set-all", aParticipantID.getURIEncoded ());
      else
        AuditHelper.onAuditCreateFailure (SMPBusinessCard.OT, aParticipantID.getURIEncoded ());

      return null;
    }

    final SMPBusinessCard aNewBusinessCard = new SMPBusinessCard (aParticipantID, aEntities);

    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("Finished createOrUpdateSMPBusinessCard");

    if (aUpdated.booleanValue ())
    {
      AuditHelper.onAuditModifySuccess (SMPBusinessCard.OT,
                                        "set-all",
                                        aParticipantID.getURIEncoded (),
                                        Integer.valueOf (aEntities.size ()));
    }
    else
    {
      AuditHelper.onAuditCreateSuccess (SMPBusinessCard.OT,
                                        aParticipantID.getURIEncoded (),
                                        Integer.valueOf (aEntities.size ()));
    }

    // Invoke generic callbacks
    m_aCBs.forEach (x -> x.onSMPBusinessCardCreatedOrUpdated (aNewBusinessCard, bSyncToDirectory));

    return aNewBusinessCard;
  }

  @NonNull
  public EChange deleteSMPBusinessCard (@Nullable final ISMPBusinessCard aSMPBusinessCard,
                                        final boolean bSyncToDirectory)
  {
    if (aSMPBusinessCard == null)
      return EChange.UNCHANGED;

    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("deleteSMPBusinessCard (" + LogEscapeHelper.getEscaped (aSMPBusinessCard.getID ()) + ")");

    final long nCount = newExecutor ().insertOrUpdateOrDelete ("DELETE FROM " + m_sTableName + " WHERE pid=?",
                                                               new ConstantPreparedStatementDataProvider (aSMPBusinessCard.getID ()));
    if (nCount <= 0)
    {
      if (LOGGER.isDebugEnabled ())
        LOGGER.debug ("Finished deleteSMPBusinessCard. Change=false");

      AuditHelper.onAuditDeleteFailure (SMPBusinessCard.OT, aSMPBusinessCard.getID (), "no-such-id");
      return EChange.UNCHANGED;
    }

    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("Finished deleteSMPBusinessCard. Change=true");

    AuditHelper.onAuditDeleteSuccess (SMPBusinessCard.OT,
                                      aSMPBusinessCard.getID (),
                                      Integer.valueOf (aSMPBusinessCard.getEntityCount ()));

    // Invoke generic callbacks
    m_aCBs.forEach (x -> x.onSMPBusinessCardDeleted (aSMPBusinessCard, bSyncToDirectory));

    return EChange.CHANGED;
  }

  @NonNull
  private static EContinue _addNames (@NonNull final SMPBusinessCardEntity aEntity,
                                      @Nullable final String sName,
                                      @Nullable final String sNames)
  {
    if (StringHelper.isNotEmpty (sNames))
    {
      // Eventually more then one name - parse JSON
      final IJsonArray aJsonArray = JsonReader.builder ().source (sNames).readAsArray ();
      if (aJsonArray != null)
        for (final IJsonObject aJsonObj : aJsonArray.iteratorObjects ())
        {
          final SMPBusinessCardName aBCName = SMPBusinessCardName.createFromJson (aJsonObj);
          if (aBCName != null)
            aEntity.names ().add (aBCName);
        }

      // Check only once at the end
      if (aEntity.names ().isEmpty ())
      {
        LOGGER.error ("The names of a Business Entity retrieved from the DB (" +
                      LogEscapeHelper.getEscaped (sNames) +
                      ") could not be parsed properly to a JSON array of JSON objects. Ignoring Business Entity.");
        return EContinue.BREAK;
      }
    }
    else
    {
      // Single name
      aEntity.names ().add (new SMPBusinessCardName (sName, null));
    }
    return EContinue.CONTINUE;
  }

  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <ISMPBusinessCard> getAllSMPBusinessCards ()
  {
    return _convertToBusinessCards (newExecutor ().queryAll ("SELECT id, pid, name, names, country, geoinfo, identifiers, websites, contacts, addon, regdate" +
                                                             " FROM " +
                                                             m_sTableName));
  }

  @NonNull
  @ReturnsMutableCopy
  @Override
  public ICommonsList <ISMPBusinessCard> getAllSMPBusinessCards (@NonNull final IPagingSpec aPagingSpec,
                                                                 @Nullable final String sSearchText)
  {
    if (aPagingSpec.isEmptyPage ())
      return new CommonsArrayList <> ();

    // A Business Card consists of 1-n rows in the DB (one per Business Entity), so both the search
    // and the paging must happen on the distinct participant IDs. A Business Card matches, if any
    // of its rows matches.
    final DBSearchCondition aSearch = DBTableColumnHelper.createSearchCondition (COLUMNS, sSearchText);
    final String sSQL = "SELECT bce.id, bce.pid, bce.name, bce.names, bce.country, bce.geoinfo, bce.identifiers, bce.websites, bce.contacts, bce.addon, bce.regdate" +
                        " FROM " +
                        m_sTableName +
                        " bce INNER JOIN (SELECT DISTINCT pid FROM " +
                        m_sTableName +
                        (aSearch.isEmpty () ? "" : " WHERE " + aSearch.getSQL ()) +
                        SMPJDBCQueryHelper.getOrderByAndPagingClause (COLUMNS, aPagingSpec) +
                        ") paged ON bce.pid=paged.pid";
    final ICommonsList <DBResultRow> aDBResult = aSearch.isEmpty () ? newExecutor ().queryAll (sSQL)
                                                                    : newExecutor ().queryAll (sSQL,
                                                                                               new ConstantPreparedStatementDataProvider (aSearch.getAllParams ()));
    final ICommonsList <ISMPBusinessCard> ret = _convertToBusinessCards (aDBResult);
    // The DB result is grouped in a Map, so the order needs to be restored
    final Comparator <ISMPBusinessCard> aComparator = TableColumnHelper.getComparator (COLUMNS, aPagingSpec);
    if (aComparator != null)
      ret.sort (aComparator);
    return ret;
  }

  @Override
  public long getSMPBusinessCardCount (@Nullable final String sSearchText)
  {
    final DBSearchCondition aSearch = DBTableColumnHelper.createSearchCondition (COLUMNS, sSearchText);
    if (aSearch.isEmpty ())
      return getSMPBusinessCardCount ();

    // Count the distinct participant IDs, because one Business Card is 1-n rows
    return newExecutor ().queryCount ("SELECT COUNT(*) FROM (SELECT DISTINCT pid FROM " +
                                      m_sTableName +
                                      " WHERE " +
                                      aSearch.getSQL () +
                                      ") matching",
                                      new ConstantPreparedStatementDataProvider (aSearch.getAllParams ()));
  }

  @NonNull
  @ReturnsMutableCopy
  private static ICommonsList <ISMPBusinessCard> _convertToBusinessCards (@Nullable final ICommonsList <DBResultRow> aDBResult)
  {
    final ICommonsList <ISMPBusinessCard> ret = new CommonsArrayList <> ();
    if (aDBResult != null)
    {
      final IIdentifierFactory aIF = SMPMetaManager.getIdentifierFactory ();

      // Group by ID
      final ICommonsMap <IParticipantIdentifier, ICommonsList <SMPBusinessCardEntity>> aEntityMap = new CommonsHashMap <> ();
      for (final DBResultRow aRow : aDBResult)
      {
        final SMPBusinessCardEntity aEntity = new SMPBusinessCardEntity (aRow.getAsString (0));
        final String sPID = aRow.getAsString (1);
        final IParticipantIdentifier aPID = aIF.parseParticipantIdentifier (sPID);
        if (aPID == null)
        {
          LOGGER.error ("The participant identifier of a Business Entity retrieved from the DB (" +
                        LogEscapeHelper.getEscaped (sPID) +
                        ") cannot be parsed properly. Ignoring Business Entity.");
          continue;
        }

        // Single name or multiple names?
        final String sName = aRow.getAsString (2);
        final String sNames = aRow.getAsString (3);
        if (_addNames (aEntity, sName, sNames).isBreak ())
          continue;
        aEntity.setCountryCode (aRow.getAsString (4));
        aEntity.setGeographicalInformation (aRow.getAsString (5));
        aEntity.identifiers ().setAll (getJsonAsBCI (aRow.getAsString (6)));
        aEntity.websiteURIs ().setAll (getJsonAsString (aRow.getAsString (7)));
        aEntity.contacts ().setAll (getJsonAsBCC (aRow.getAsString (8)));
        aEntity.setAdditionalInformation (aRow.getAsString (9));
        aEntity.setRegistrationDate (aRow.get (10).getAsLocalDate ());
        aEntityMap.computeIfAbsent (aPID, k -> new CommonsArrayList <> ()).add (aEntity);
      }

      // Convert
      for (final Map.Entry <IParticipantIdentifier, ICommonsList <SMPBusinessCardEntity>> aEntry : aEntityMap.entrySet ())
      {
        final IParticipantIdentifier aPID = aEntry.getKey ();
        ret.add (new SMPBusinessCard (aPID, aEntry.getValue ()));
      }
    }
    return ret;
  }

  @NonNull
  @ReturnsMutableCopy
  public ICommonsSet <String> getAllSMPBusinessCardIDs ()
  {
    final ICommonsSet <String> ret = new CommonsHashSet <> ();
    final ICommonsList <DBResultRow> aDBResult = newExecutor ().queryAll ("SELECT pid" + " FROM " + m_sTableName);
    if (aDBResult != null)
      for (final DBResultRow aRow : aDBResult)
        ret.add (aRow.getAsString (0));
    return ret;
  }

  public boolean containsSMPBusinessCardOfID (@Nullable final IParticipantIdentifier aID)
  {
    if (aID == null)
      return false;

    final long nCount = newExecutor ().queryCount ("SELECT COUNT(*) FROM " + m_sTableName + " WHERE pid=?",
                                                   new ConstantPreparedStatementDataProvider (aID.getURIEncoded ()));
    return nCount > 0;
  }

  @Nullable
  public ISMPBusinessCard getSMPBusinessCardOfID (@Nullable final IParticipantIdentifier aID)
  {
    if (aID == null)
      return null;

    final ICommonsList <DBResultRow> aDBResult = newExecutor ().queryAll ("SELECT id, name, names, country, geoinfo, identifiers, websites, contacts, addon, regdate" +
                                                                          " FROM " +
                                                                          m_sTableName +
                                                                          " WHERE pid=?",
                                                                          new ConstantPreparedStatementDataProvider (aID.getURIEncoded ()));
    if (aDBResult == null)
      return null;

    if (aDBResult.isEmpty ())
      return null;

    final ICommonsList <SMPBusinessCardEntity> aEntities = new CommonsArrayList <> ();
    for (final DBResultRow aRow : aDBResult)
    {
      final SMPBusinessCardEntity aEntity = new SMPBusinessCardEntity (aRow.getAsString (0));
      final String sName = aRow.getAsString (1);
      final String sNames = aRow.getAsString (2);
      if (_addNames (aEntity, sName, sNames).isBreak ())
        continue;
      aEntity.setCountryCode (aRow.getAsString (3));
      aEntity.setGeographicalInformation (aRow.getAsString (4));
      aEntity.identifiers ().setAll (getJsonAsBCI (aRow.getAsString (5)));
      aEntity.websiteURIs ().setAll (getJsonAsString (aRow.getAsString (6)));
      aEntity.contacts ().setAll (getJsonAsBCC (aRow.getAsString (7)));
      aEntity.setAdditionalInformation (aRow.getAsString (8));
      aEntity.setRegistrationDate (aRow.get (9).getAsLocalDate ());
      aEntities.add (aEntity);
    }
    return new SMPBusinessCard (aID, aEntities);
  }

  @Nonnegative
  public long getSMPBusinessCardCount ()
  {
    // MySql is sensitive to spaces in query, so no space between count and ( is allowed
    return newExecutor ().queryCount ("SELECT COUNT(DISTINCT pid) FROM " + m_sTableName);
  }
}
