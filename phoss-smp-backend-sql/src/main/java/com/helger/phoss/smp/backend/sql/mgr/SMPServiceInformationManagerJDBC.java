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

import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.Nonnegative;
import com.helger.annotation.style.MustImplementEqualsAndHashcode;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.annotation.style.ReturnsMutableObject;
import com.helger.base.callback.CallbackList;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.equals.EqualsHelper;
import com.helger.base.hashcode.HashCodeGenerator;
import com.helger.base.numeric.mutable.MutableBoolean;
import com.helger.base.state.EChange;
import com.helger.base.state.ESuccess;
import com.helger.base.string.StringHelper;
import com.helger.base.wrapper.Wrapper;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.CommonsHashMap;
import com.helger.collection.commons.CommonsLinkedHashSet;
import com.helger.collection.commons.ICommonsList;
import com.helger.collection.commons.ICommonsMap;
import com.helger.collection.commons.ICommonsOrderedSet;
import com.helger.collection.paging.IPagingSpec;
import com.helger.collection.paging.TableColumnHelper;
import com.helger.datetime.xml.XMLOffsetDateTime;
import com.helger.db.api.helper.DBValueHelper;
import com.helger.db.api.paging.DBSearchCondition;
import com.helger.db.api.paging.DBTableColumnHelper;
import com.helger.db.jdbc.callback.ConstantPreparedStatementDataProvider;
import com.helger.db.jdbc.executor.DBExecutor;
import com.helger.db.jdbc.executor.DBResultRow;
import com.helger.db.jdbc.mgr.AbstractJDBCEnabledManager;
import com.helger.peppolid.CIdentifier;
import com.helger.peppolid.IDocumentTypeIdentifier;
import com.helger.peppolid.IParticipantIdentifier;
import com.helger.peppolid.IProcessIdentifier;
import com.helger.peppolid.simple.doctype.SimpleDocumentTypeIdentifier;
import com.helger.peppolid.simple.participant.SimpleParticipantIdentifier;
import com.helger.peppolid.simple.process.SimpleProcessIdentifier;
import com.helger.phoss.smp.backend.sql.SMPJDBCQueryHelper;
import com.helger.phoss.smp.domain.SMPMetaManager;
import com.helger.phoss.smp.domain.serviceinfo.ESMPServiceInformationColumn;
import com.helger.phoss.smp.domain.serviceinfo.EndpointUsageInfo;
import com.helger.phoss.smp.domain.serviceinfo.IEndpointUsageInfo;
import com.helger.phoss.smp.domain.serviceinfo.ISMPEndpoint;
import com.helger.phoss.smp.domain.serviceinfo.ISMPProcess;
import com.helger.phoss.smp.domain.serviceinfo.ISMPServiceInformation;
import com.helger.phoss.smp.domain.serviceinfo.ISMPServiceInformationCallback;
import com.helger.phoss.smp.domain.serviceinfo.ISMPServiceInformationManager;
import com.helger.phoss.smp.domain.serviceinfo.SMPEndpoint;
import com.helger.phoss.smp.domain.serviceinfo.SMPProcess;
import com.helger.phoss.smp.domain.serviceinfo.SMPServiceInformation;
import com.helger.phoss.smp.security.SMPCertificateHelper;
import com.helger.photon.audit.AuditHelper;

/**
 * A JDBC based implementation of the {@link ISMPServiceInformationManager} interface.
 *
 * @author Philip Helger
 * @since 5.3.0
 */
public final class SMPServiceInformationManagerJDBC extends AbstractJDBCEnabledManager implements
                                                    ISMPServiceInformationManager
{
  private static final ESMPServiceInformationColumn [] COLUMNS = ESMPServiceInformationColumn.values ();

  @MustImplementEqualsAndHashcode
  private static final class DocTypeAndExtension
  {
    final IDocumentTypeIdentifier m_aDocTypeID;
    final String m_sExt;

    public DocTypeAndExtension (@NonNull final IDocumentTypeIdentifier aDocTypeID, final String sExt)
    {
      m_aDocTypeID = aDocTypeID;
      m_sExt = sExt;
    }

    @Override
    public boolean equals (final Object o)
    {
      if (o == this)
        return true;
      if (o == null || !getClass ().equals (o.getClass ()))
        return false;
      final DocTypeAndExtension rhs = (DocTypeAndExtension) o;
      return m_aDocTypeID.equals (rhs.m_aDocTypeID) && EqualsHelper.equals (m_sExt, rhs.m_sExt);
    }

    @Override
    public int hashCode ()
    {
      return new HashCodeGenerator (this).append (m_aDocTypeID).append (m_sExt).getHashCode ();
    }
  }

  private final String m_sTableNameSG;
  private final String m_sTableNameSM;
  private final String m_sTableNameP;
  private final String m_sTableNameE;
  private final CallbackList <ISMPServiceInformationCallback> m_aCBs = new CallbackList <> ();

  /**
   * Constructor
   *
   * @param aDBExecSupplier
   *        The supplier for {@link DBExecutor} objects. May not be <code>null</code>.
   * @param sTableNamePrefix
   *        The table name prefix to be used. May not be <code>null</code>.
   */
  public SMPServiceInformationManagerJDBC (@NonNull final Supplier <? extends DBExecutor> aDBExecSupplier,
                                           @NonNull final String sTableNamePrefix)
  {
    super (aDBExecSupplier);
    ValueEnforcer.notNull (sTableNamePrefix, "TableNamePrefix");
    m_sTableNameSG = sTableNamePrefix + "smp_service_group";
    m_sTableNameSM = sTableNamePrefix + "smp_service_metadata";
    m_sTableNameP = sTableNamePrefix + "smp_process";
    m_sTableNameE = sTableNamePrefix + "smp_endpoint";
  }

  /**
   * Oracle stores an empty string as <code>NULL</code>. To get the same results on all databases,
   * optional values are always written and read as <code>NULL</code> if they are empty.
   *
   * @param s
   *        Source string. May be <code>null</code>.
   * @return <code>null</code> if the source string is empty, the source string otherwise.
   */
  @Nullable
  private static String _getNullIfEmpty (@Nullable final String s)
  {
    return StringHelper.isEmpty (s) ? null : s;
  }

  private void _updateLastModification (@NonNull final DBExecutor aExecutor,
                                        @NonNull final IParticipantIdentifier aParticipantID)
  {
    SMPServiceGroupManagerJDBC.updateLastModification (aExecutor,
                                                       m_sTableNameSG,
                                                       aParticipantID.getScheme (),
                                                       aParticipantID.getValue (),
                                                       SMPMetaManager.getTimestampMgr ().getCurrentDateTimeUTC ());
  }

  /**
   * Perform a bulk update of the endpoint table and update the last modification of all affected
   * service groups in the same transaction.
   *
   * @param sSet
   *        The SQL SET clause without the "SET" keyword. May not be <code>null</code>.
   * @param aSetParams
   *        The parameters of the SET clause. May not be <code>null</code>.
   * @param sWhere
   *        The SQL WHERE clause without the "WHERE" keyword. May not be <code>null</code>.
   * @param aWhereParams
   *        The parameters of the WHERE clause. May not be <code>null</code>.
   * @return The number of modified endpoints. Always &ge; 0.
   */
  @Nonnegative
  private long _updateEndpointsAndLastModification (@NonNull final String sSet,
                                                    @NonNull final ICommonsList <Object> aSetParams,
                                                    @NonNull final String sWhere,
                                                    @NonNull final ICommonsList <Object> aWhereParams)
  {
    final Wrapper <Long> ret = new Wrapper <> (Long.valueOf (0));
    final DBExecutor aExecutor = newExecutor ();
    final ESuccess eSuccess = aExecutor.performInTransaction (() -> {
      // Find all affected participants before the update changes the matching values
      final ICommonsList <DBResultRow> aDBResult = aExecutor.queryAll ("SELECT DISTINCT businessIdentifierScheme, businessIdentifier FROM " +
                                                                       m_sTableNameE +
                                                                       " WHERE " +
                                                                       sWhere,
                                                                       new ConstantPreparedStatementDataProvider (aWhereParams));
      if (aDBResult != null && aDBResult.isNotEmpty ())
      {
        final ICommonsList <Object> aParams = new CommonsArrayList <> (aSetParams);
        aParams.addAll (aWhereParams);
        final long nCount = aExecutor.insertOrUpdateOrDelete ("UPDATE " + m_sTableNameE + " SET " + sSet + " WHERE " + sWhere,
                                                              new ConstantPreparedStatementDataProvider (aParams));
        if (nCount > 0)
        {
          final OffsetDateTime aLastModDT = SMPMetaManager.getTimestampMgr ().getCurrentDateTimeUTC ();
          for (final DBResultRow aRow : aDBResult)
            SMPServiceGroupManagerJDBC.updateLastModification (aExecutor,
                                                               m_sTableNameSG,
                                                               aRow.getAsString (0),
                                                               aRow.getAsString (1),
                                                               aLastModDT);
          ret.set (Long.valueOf (nCount));
        }
      }
    });
    if (eSuccess.isFailure ())
      return 0;
    return ret.get ().longValue ();
  }

  @NonNull
  @ReturnsMutableObject
  public CallbackList <ISMPServiceInformationCallback> serviceInformationCallbacks ()
  {
    return m_aCBs;
  }

  @NonNull
  public ESuccess mergeSMPServiceInformation (@NonNull final ISMPServiceInformation aSMPServiceInformation)
  {
    ValueEnforcer.notNull (aSMPServiceInformation, "ServiceInformation");

    final MutableBoolean aUpdated = new MutableBoolean (false);

    final DBExecutor aExecutor = newExecutor ();
    final ESuccess eSuccess = aExecutor.performInTransaction (() -> {
      // Simply delete the old one
      final EChange eDeleted = _deleteSMPServiceInformationNoCallback (aExecutor, aSMPServiceInformation);
      aUpdated.set (eDeleted.isChanged ());

      // Insert new processes
      final IParticipantIdentifier aPID = aSMPServiceInformation.getServiceGroupParticipantIdentifier ();
      final IDocumentTypeIdentifier aDocTypeID = aSMPServiceInformation.getDocumentTypeIdentifier ();

      aExecutor.insertOrUpdateOrDelete ("INSERT INTO " +
                                        m_sTableNameSM +
                                        " (businessIdentifierScheme, businessIdentifier, documentIdentifierScheme, documentIdentifier, extension) VALUES (?, ?, ?, ?, ?)",
                                        new ConstantPreparedStatementDataProvider (aPID.getScheme (),
                                                                                   aPID.getValue (),
                                                                                   aDocTypeID.getScheme (),
                                                                                   aDocTypeID.getValue (),
                                                                                   aSMPServiceInformation.getExtensions ()
                                                                                                         .getExtensionsAsJsonString ()));

      for (final ISMPProcess aProcess : aSMPServiceInformation.getAllProcesses ())
      {
        final IProcessIdentifier aProcessID = aProcess.getProcessIdentifier ();
        aExecutor.insertOrUpdateOrDelete ("INSERT INTO " +
                                          m_sTableNameP +
                                          " (businessIdentifierScheme, businessIdentifier, documentIdentifierScheme, documentIdentifier, processIdentifierType, processIdentifier, extension) VALUES (?, ?, ?, ?, ?, ?, ?)",
                                          new ConstantPreparedStatementDataProvider (aPID.getScheme (),
                                                                                     aPID.getValue (),
                                                                                     aDocTypeID.getScheme (),
                                                                                     aDocTypeID.getValue (),
                                                                                     aProcessID.getScheme (),
                                                                                     aProcessID.getValue (),
                                                                                     aProcess.getExtensions ()
                                                                                             .getExtensionsAsJsonString ()));
        // Insert new endpoints
        for (final ISMPEndpoint aEndpoint : aProcess.getAllEndpoints ())
        {
          aExecutor.insertOrUpdateOrDelete ("INSERT INTO " +
                                            m_sTableNameE +
                                            " (id, businessIdentifierScheme, businessIdentifier, documentIdentifierScheme, documentIdentifier, processIdentifierType, processIdentifier," +
                                            " certificate, endpointReference, minimumAuthenticationLevel, requireBusinessLevelSignature, serviceActivationDate, serviceDescription, serviceExpirationDate, technicalContactUrl, technicalInformationUrl, transportProfile," +
                                            " extension) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                                            new ConstantPreparedStatementDataProvider (aEndpoint.getID (),
                                                                                       aPID.getScheme (),
                                                                                       aPID.getValue (),
                                                                                       aDocTypeID.getScheme (),
                                                                                       aDocTypeID.getValue (),
                                                                                       aProcessID.getScheme (),
                                                                                       aProcessID.getValue (),
                                                                                       StringHelper.getNotNull (aEndpoint.getCertificate ()),
                                                                                       StringHelper.getNotNull (aEndpoint.getEndpointReference ()),
                                                                                       _getNullIfEmpty (aEndpoint.getMinimumAuthenticationLevel ()),
                                                                                       Boolean.valueOf (aEndpoint.isRequireBusinessLevelSignature ()),
                                                                                       DBValueHelper.toTimestamp (aEndpoint.getServiceActivationDateTime ()),
                                                                                       StringHelper.getNotNull (aEndpoint.getServiceDescription ()),
                                                                                       DBValueHelper.toTimestamp (aEndpoint.getServiceExpirationDateTime ()),
                                                                                       StringHelper.getNotNull (aEndpoint.getTechnicalContactUrl ()),
                                                                                       _getNullIfEmpty (aEndpoint.getTechnicalInformationUrl ()),
                                                                                       aEndpoint.getTransportProfile (),
                                                                                       aEndpoint.getExtensions ()
                                                                                                .getExtensionsAsJsonString ()));
        }
      }

      _updateLastModification (aExecutor, aPID);
    });
    if (eSuccess.isFailure ())
      return ESuccess.FAILURE;

    // Callback outside of transaction
    if (aUpdated.booleanValue ())
    {
      AuditHelper.onAuditModifySuccess (SMPServiceInformation.OT,
                                        "set-all",
                                        aSMPServiceInformation.getID (),
                                        aSMPServiceInformation.getServiceGroupID (),
                                        aSMPServiceInformation.getDocumentTypeIdentifier ().getURIEncoded (),
                                        aSMPServiceInformation.getAllProcesses (),
                                        aSMPServiceInformation.getExtensions ().getExtensionsAsJsonString ());

      m_aCBs.forEach (x -> x.onSMPServiceInformationUpdated (aSMPServiceInformation));
    }
    else
    {
      AuditHelper.onAuditCreateSuccess (SMPServiceInformation.OT,
                                        aSMPServiceInformation.getID (),
                                        aSMPServiceInformation.getServiceGroupID (),
                                        aSMPServiceInformation.getDocumentTypeIdentifier ().getURIEncoded (),
                                        aSMPServiceInformation.getAllProcesses (),
                                        aSMPServiceInformation.getExtensions ().getExtensionsAsJsonString ());
      m_aCBs.forEach (x -> x.onSMPServiceInformationCreated (aSMPServiceInformation));
    }

    return ESuccess.SUCCESS;
  }

  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <ISMPEndpoint> getAllSMPEndpoints (@Nullable final IParticipantIdentifier aParticipantID,
                                                         @Nullable final IDocumentTypeIdentifier aDocTypeID,
                                                         @Nullable final IProcessIdentifier aProcessID,
                                                         @Nullable final String sTransportProfileID)
  {
    final ICommonsList <ISMPEndpoint> ret = new CommonsArrayList <> ();
    final ISMPServiceInformation aServiceInfo = getSMPServiceInformationOfServiceGroupAndDocumentType (aParticipantID,
                                                                                                       aDocTypeID);
    if (aServiceInfo != null)
    {
      final ISMPProcess aProcess = aServiceInfo.getProcessOfID (aProcessID);
      if (aProcess != null)
      {
        ret.addAll (aProcess.getAllEndpointsOfTransportProfile (sTransportProfileID));
      }
    }
    return ret;
  }

  @NonNull
  private EChange _deleteSMPServiceInformationNoCallback (@NonNull final DBExecutor aExecutor,
                                                          @NonNull final ISMPServiceInformation aSMPServiceInformation)
  {
    final Wrapper <Long> ret = new Wrapper <> (Long.valueOf (-1));
    final ESuccess eSuccess = aExecutor.performInTransaction (() -> {
      final IParticipantIdentifier aPID = aSMPServiceInformation.getServiceGroupParticipantIdentifier ();
      final IDocumentTypeIdentifier aDocTypeID = aSMPServiceInformation.getDocumentTypeIdentifier ();
      final String sWhereSI = " WHERE businessIdentifierScheme=? AND businessIdentifier=? AND documentIdentifierScheme=? AND documentIdentifier=?";
      final ICommonsList <Object> aSIParams = new CommonsArrayList <> (aPID.getScheme (),
                                                                       aPID.getValue (),
                                                                       aDocTypeID.getScheme (),
                                                                       aDocTypeID.getValue ());

      // On MySQL and MariaDB (InnoDB, REPEATABLE READ) a DELETE that matches no row locks the gap in
      // the index, and parallel INSERTs into the same gap deadlock (issue #600). Therefore the
      // existing rows are read without locking first, and only these rows are deleted by their
      // primary key.
      long nCountEP = 0;
      final ICommonsList <DBResultRow> aEPRows = aExecutor.queryAll ("SELECT id FROM " + m_sTableNameE + sWhereSI,
                                                                     new ConstantPreparedStatementDataProvider (aSIParams));
      if (aEPRows != null)
        for (final DBResultRow aRow : aEPRows)
          nCountEP += aExecutor.insertOrUpdateOrDelete ("DELETE FROM " + m_sTableNameE + " WHERE id=?",
                                                        new ConstantPreparedStatementDataProvider (aRow.getAsString (0)));

      long nCountProc = 0;
      final ICommonsList <DBResultRow> aProcRows = aExecutor.queryAll ("SELECT processIdentifierType, processIdentifier FROM " +
                                                                       m_sTableNameP +
                                                                       sWhereSI,
                                                                       new ConstantPreparedStatementDataProvider (aSIParams));
      if (aProcRows != null)
        for (final DBResultRow aRow : aProcRows)
        {
          final ICommonsList <Object> aProcParams = new CommonsArrayList <> (aSIParams);
          aProcParams.add (aRow.getAsString (0));
          aProcParams.add (aRow.getAsString (1));
          nCountProc += aExecutor.insertOrUpdateOrDelete ("DELETE FROM " +
                                                          m_sTableNameP +
                                                          sWhereSI +
                                                          " AND processIdentifierType=? AND processIdentifier=?",
                                                          new ConstantPreparedStatementDataProvider (aProcParams));
        }

      long nCountSM = 0;
      final ICommonsList <DBResultRow> aSMRows = aExecutor.queryAll ("SELECT documentIdentifier FROM " +
                                                                     m_sTableNameSM +
                                                                     sWhereSI,
                                                                     new ConstantPreparedStatementDataProvider (aSIParams));
      if (aSMRows != null && aSMRows.isNotEmpty ())
        nCountSM = aExecutor.insertOrUpdateOrDelete ("DELETE FROM " + m_sTableNameSM + sWhereSI,
                                                     new ConstantPreparedStatementDataProvider (aSIParams));

      final long nCount = nCountEP + nCountProc + nCountSM;
      if (nCount > 0)
        _updateLastModification (aExecutor, aPID);
      ret.set (Long.valueOf (nCount));
    });
    if (eSuccess.isFailure ())
      return EChange.UNCHANGED;
    return EChange.valueOf (ret.get ().longValue () > 0);
  }

  @NonNull
  public EChange deleteSMPServiceInformation (@Nullable final ISMPServiceInformation aSMPServiceInformation)
  {
    if (aSMPServiceInformation == null)
      return EChange.UNCHANGED;

    // Main deletion
    if (_deleteSMPServiceInformationNoCallback (newExecutor (), aSMPServiceInformation).isUnchanged ())
    {
      AuditHelper.onAuditDeleteFailure (SMPServiceInformation.OT, "no-such-id", aSMPServiceInformation.getID ());
      return EChange.UNCHANGED;
    }

    AuditHelper.onAuditDeleteSuccess (SMPServiceInformation.OT, aSMPServiceInformation.getID ());

    // Callback outside of transaction
    m_aCBs.forEach (x -> x.onSMPServiceInformationDeleted (aSMPServiceInformation));

    return EChange.CHANGED;
  }

  @NonNull
  public EChange deleteAllSMPServiceInformationOfServiceGroup (@Nullable final IParticipantIdentifier aParticipantID)
  {
    if (aParticipantID == null)
      return EChange.UNCHANGED;

    final Wrapper <Long> ret = new Wrapper <> (Long.valueOf (0));
    final Wrapper <ICommonsList <ISMPServiceInformation>> aAllDeleted = new Wrapper <> ();
    final DBExecutor aExecutor = newExecutor ();
    final ESuccess eSuccess = aExecutor.performInTransaction (() -> {
      // get the old ones first
      aAllDeleted.set (_getAllSMPServiceInformationOfServiceGroup (aExecutor, aParticipantID));

      final long nCountEP = aExecutor.insertOrUpdateOrDelete ("DELETE FROM " +
                                                              m_sTableNameE +
                                                              " WHERE businessIdentifierScheme=? AND businessIdentifier=?",
                                                              new ConstantPreparedStatementDataProvider (aParticipantID.getScheme (),
                                                                                                         aParticipantID.getValue ()));
      final long nCountProc = aExecutor.insertOrUpdateOrDelete ("DELETE FROM " +
                                                                m_sTableNameP +
                                                                " WHERE businessIdentifierScheme=? AND businessIdentifier=?",
                                                                new ConstantPreparedStatementDataProvider (aParticipantID.getScheme (),
                                                                                                           aParticipantID.getValue ()));
      final long nCountSM = aExecutor.insertOrUpdateOrDelete ("DELETE FROM " +
                                                              m_sTableNameSM +
                                                              " WHERE businessIdentifierScheme=? AND businessIdentifier=?",
                                                              new ConstantPreparedStatementDataProvider (aParticipantID.getScheme (),
                                                                                                         aParticipantID.getValue ()));
      final long nCount = nCountEP + nCountProc + nCountSM;
      if (nCount > 0)
        _updateLastModification (aExecutor, aParticipantID);
      ret.set (Long.valueOf (nCount));
    });
    if (eSuccess.isFailure () || ret.get ().longValue () <= 0)
    {
      AuditHelper.onAuditDeleteFailure (SMPServiceInformation.OT, "no-such-id", aParticipantID.getURIEncoded ());
      return EChange.UNCHANGED;
    }

    // Callback outside of transaction
    if (aAllDeleted.isSet ())
      for (final ISMPServiceInformation aSMPServiceInformation : aAllDeleted.get ())
      {
        AuditHelper.onAuditDeleteSuccess (SMPServiceInformation.OT, aSMPServiceInformation.getID ());
        m_aCBs.forEach (x -> x.onSMPServiceInformationDeleted (aSMPServiceInformation));
      }

    return EChange.CHANGED;
  }

  @NonNull
  public EChange deleteSMPProcess (@Nullable final ISMPServiceInformation aSMPServiceInformation,
                                   @Nullable final ISMPProcess aProcess)
  {
    if (aSMPServiceInformation == null || aProcess == null)
      return EChange.UNCHANGED;

    final Wrapper <Long> ret = new Wrapper <> (Long.valueOf (0));
    final DBExecutor aExecutor = newExecutor ();
    final ESuccess eSuccess = aExecutor.performInTransaction (() -> {
      final IParticipantIdentifier aPID = aSMPServiceInformation.getServiceGroupParticipantIdentifier ();
      final IDocumentTypeIdentifier aDocTypeID = aSMPServiceInformation.getDocumentTypeIdentifier ();
      final IProcessIdentifier aProcessID = aProcess.getProcessIdentifier ();
      final long nCountEP = aExecutor.insertOrUpdateOrDelete ("DELETE FROM " +
                                                              m_sTableNameE +
                                                              " WHERE businessIdentifierScheme=? AND businessIdentifier=? AND documentIdentifierScheme=? AND documentIdentifier=? AND processIdentifierType=? AND processIdentifier=?",
                                                              new ConstantPreparedStatementDataProvider (aPID.getScheme (),
                                                                                                         aPID.getValue (),
                                                                                                         aDocTypeID.getScheme (),
                                                                                                         aDocTypeID.getValue (),
                                                                                                         aProcessID.getScheme (),
                                                                                                         aProcessID.getValue ()));
      final long nCountProc = aExecutor.insertOrUpdateOrDelete ("DELETE FROM " +
                                                                m_sTableNameP +
                                                                " WHERE businessIdentifierScheme=? AND businessIdentifier=? AND documentIdentifierScheme=? AND documentIdentifier=? AND processIdentifierType=? AND processIdentifier=?",
                                                                new ConstantPreparedStatementDataProvider (aPID.getScheme (),
                                                                                                           aPID.getValue (),
                                                                                                           aDocTypeID.getScheme (),
                                                                                                           aDocTypeID.getValue (),
                                                                                                           aProcessID.getScheme (),
                                                                                                           aProcessID.getValue ()));
      final long nCount = nCountEP + nCountProc;
      if (nCount > 0)
        _updateLastModification (aExecutor, aPID);
      ret.set (Long.valueOf (nCount));
    });
    if (eSuccess.isFailure ())
      return EChange.UNCHANGED;

    if (ret.get ().longValue () <= 0)
      return EChange.UNCHANGED;

    // The service information itself still exists - it just contains one
    // process less
    m_aCBs.forEach (x -> x.onSMPServiceInformationUpdated (aSMPServiceInformation));

    return EChange.CHANGED;
  }

  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <ISMPServiceInformation> getAllSMPServiceInformation ()
  {
    final ICommonsList <ISMPServiceInformation> ret = new CommonsArrayList <> ();
    forEachSMPServiceInformation (ret::add);
    return ret;
  }

  @NonNull
  @ReturnsMutableCopy
  @Override
  public ICommonsList <ISMPServiceInformation> getAllSMPServiceInformation (@NonNull final IPagingSpec aPagingSpec,
                                                                            @Nullable final String sSearchText)
  {
    final ICommonsList <ISMPServiceInformation> ret = new CommonsArrayList <> ();
    if (aPagingSpec.isEmptyPage ())
      return ret;

    final DBSearchCondition aSearch = DBTableColumnHelper.createSearchCondition (COLUMNS, sSearchText);
    _forEachSMPServiceInformation ((aSearch.isEmpty () ? "" : " WHERE " + aSearch.getSQL ()) +
                                   SMPJDBCQueryHelper.getOrderByAndPagingClause (COLUMNS, aPagingSpec),
                                   aSearch.getAllParams (),
                                   ret::add);
    // The DB result is grouped in a Map, so the order needs to be restored
    final Comparator <ISMPServiceInformation> aComparator = TableColumnHelper.getComparator (COLUMNS, aPagingSpec);
    if (aComparator != null)
      ret.sort (aComparator);
    return ret;
  }

  @Override
  public long getSMPServiceInformationCount (@Nullable final String sSearchText)
  {
    final DBSearchCondition aSearch = DBTableColumnHelper.createSearchCondition (COLUMNS, sSearchText);
    if (aSearch.isEmpty ())
      return getSMPServiceInformationCount ();

    return newExecutor ().queryCount ("SELECT COUNT(*) FROM " + m_sTableNameSM + " sm WHERE " + aSearch.getSQL (),
                                      new ConstantPreparedStatementDataProvider (aSearch.getAllParams ()));
  }

  public void forEachSMPServiceInformation (@NonNull final Consumer <? super ISMPServiceInformation> aConsumer)
  {
    _forEachSMPServiceInformation (null, null, aConsumer);
  }

  private void _forEachSMPServiceInformation (@Nullable final String sServiceMetadataSuffix,
                                              @Nullable final ICommonsList <Object> aParams,
                                              @NonNull final Consumer <? super ISMPServiceInformation> aConsumer)
  {
    // If only a single page shall be returned, the paging must happen on the
    // Service Metadata level, because the joins create multiple rows per
    // Service Information object
    final String sServiceMetadataTable = sServiceMetadataSuffix == null ? m_sTableNameSM
                                                                        : "(SELECT businessIdentifierScheme, businessIdentifier, documentIdentifierScheme, documentIdentifier, extension FROM " +
                                                                          m_sTableNameSM +
                                                                          " sm" +
                                                                          sServiceMetadataSuffix +
                                                                          ")";
    final String sSQL = "SELECT sm.businessIdentifierScheme, sm.businessIdentifier, sm.documentIdentifierScheme, sm.documentIdentifier, sm.extension," +
                        "   sp.processIdentifierType, sp.processIdentifier, sp.extension," +
                        "   se.id, se.transportProfile, se.endpointReference, se.requireBusinessLevelSignature, se.minimumAuthenticationLevel," +
                        "     se.serviceActivationDate, se.serviceExpirationDate, se.certificate, se.serviceDescription," +
                        "     se.technicalContactUrl, se.technicalInformationUrl, se.extension" +
                        " FROM " +
                        sServiceMetadataTable +
                        " sm" +
                        " INNER JOIN " +
                        m_sTableNameP +
                        " sp" +
                        "   ON sm.businessIdentifierScheme=sp.businessIdentifierScheme AND sm.businessIdentifier=sp.businessIdentifier" +
                        "   AND sm.documentIdentifierScheme=sp.documentIdentifierScheme AND sm.documentIdentifier=sp.documentIdentifier" +
                        " INNER JOIN " +
                        m_sTableNameE +
                        " se" +
                        "   ON sp.businessIdentifierScheme=se.businessIdentifierScheme AND sp.businessIdentifier=se.businessIdentifier" +
                        "   AND sp.documentIdentifierScheme=se.documentIdentifierScheme AND sp.documentIdentifier=se.documentIdentifier" +
                        "   AND sp.processIdentifierType=se.processIdentifierType AND sp.processIdentifier=se.processIdentifier";
    final ICommonsList <DBResultRow> aDBResult = aParams == null || aParams.isEmpty () ? newExecutor ().queryAll (sSQL)
                                                                                       : newExecutor ().queryAll (sSQL,
                                                                                                                  new ConstantPreparedStatementDataProvider (aParams));

    final ICommonsMap <IParticipantIdentifier, ICommonsMap <DocTypeAndExtension, ICommonsMap <SMPProcess, ICommonsList <SMPEndpoint>>>> aGrouping = new CommonsHashMap <> ();
    if (aDBResult != null)
      for (final DBResultRow aDBRow : aDBResult)
      {
        // Participant ID
        final IParticipantIdentifier aParticipantID = new SimpleParticipantIdentifier (aDBRow.getAsString (0),
                                                                                       aDBRow.getAsString (1));
        // Document type ID and extension
        final IDocumentTypeIdentifier aDocTypeID = new SimpleDocumentTypeIdentifier (aDBRow.getAsString (2),
                                                                                     aDBRow.getAsString (3));
        final String sServiceInformationExtension = aDBRow.getAsString (4);
        // Process without endpoints
        final SMPProcess aProcess = new SMPProcess (new SimpleProcessIdentifier (aDBRow.getAsString (5),
                                                                                 aDBRow.getAsString (6)),
                                                    null,
                                                    aDBRow.getAsString (7));
        // Don't add endpoint to process, because that impacts
        // SMPProcess.equals/hashcode
        final SMPEndpoint aEndpoint = new SMPEndpoint (aDBRow.getAsString (8),
                                                       aDBRow.getAsString (9),
                                                       StringHelper.getNotNull (aDBRow.getAsString (10)),
                                                       aDBRow.getAsBoolean (11,
                                                                            SMPEndpoint.DEFAULT_REQUIRES_BUSINESS_LEVEL_SIGNATURE),
                                                       _getNullIfEmpty (aDBRow.getAsString (12)),
                                                       aDBRow.getAsXMLOffsetDateTime (13),
                                                       aDBRow.getAsXMLOffsetDateTime (14),
                                                       StringHelper.getNotNull (aDBRow.getAsString (15)),
                                                       StringHelper.getNotNull (aDBRow.getAsString (16)),
                                                       StringHelper.getNotNull (aDBRow.getAsString (17)),
                                                       _getNullIfEmpty (aDBRow.getAsString (18)),
                                                       aDBRow.getAsString (19));
        aGrouping.computeIfAbsent (aParticipantID, k -> new CommonsHashMap <> ())
                 .computeIfAbsent (new DocTypeAndExtension (aDocTypeID, sServiceInformationExtension),
                                   k -> new CommonsHashMap <> ())
                 .computeIfAbsent (aProcess, k -> new CommonsArrayList <> ())
                 .add (aEndpoint);
      }

    // Per participant ID
    for (final Map.Entry <IParticipantIdentifier, ICommonsMap <DocTypeAndExtension, ICommonsMap <SMPProcess, ICommonsList <SMPEndpoint>>>> aEntry : aGrouping.entrySet ())
    {
      final IParticipantIdentifier aParticipantID = aEntry.getKey ();

      // Per document type ID
      for (final Map.Entry <DocTypeAndExtension, ICommonsMap <SMPProcess, ICommonsList <SMPEndpoint>>> aEntry2 : aEntry.getValue ()
                                                                                                                       .entrySet ())
      {
        // Flatten list
        final ICommonsList <SMPProcess> aProcesses = new CommonsArrayList <> ();
        for (final Map.Entry <SMPProcess, ICommonsList <SMPEndpoint>> aEntry3 : aEntry2.getValue ().entrySet ())
        {
          final SMPProcess aProcess = aEntry3.getKey ();
          aProcess.addEndpoints (aEntry3.getValue ());
          aProcesses.add (aProcess);
        }

        final DocTypeAndExtension aDE = aEntry2.getKey ();
        aConsumer.accept (new SMPServiceInformation (aParticipantID, aDE.m_aDocTypeID, aProcesses, aDE.m_sExt));
      }
    }
  }

  @Nonnegative
  public long getSMPServiceInformationCount ()
  {
    return newExecutor ().queryCount ("SELECT COUNT(*) FROM " + m_sTableNameSM);
  }

  @NonNull
  @ReturnsMutableCopy
  private ICommonsList <ISMPServiceInformation> _getAllSMPServiceInformationOfServiceGroup (@NonNull final DBExecutor aExecutor,
                                                                                            @Nullable final IParticipantIdentifier aParticipantID)
  {
    final ICommonsList <ISMPServiceInformation> ret = new CommonsArrayList <> ();
    if (aParticipantID != null)
    {
      final ICommonsList <DBResultRow> aDBResult = aExecutor.queryAll ("SELECT sm.documentIdentifierScheme, sm.documentIdentifier, sm.extension," +
                                                                       "   sp.processIdentifierType, sp.processIdentifier, sp.extension," +
                                                                       "   se.id, se.transportProfile, se.endpointReference, se.requireBusinessLevelSignature, se.minimumAuthenticationLevel," +
                                                                       "     se.serviceActivationDate, se.serviceExpirationDate, se.certificate, se.serviceDescription," +
                                                                       "     se.technicalContactUrl, se.technicalInformationUrl, se.extension" +
                                                                       " FROM " +
                                                                       m_sTableNameSM +
                                                                       " sm" +
                                                                       " INNER JOIN " +
                                                                       m_sTableNameP +
                                                                       " sp" +
                                                                       "   ON sm.businessIdentifierScheme=sp.businessIdentifierScheme AND sm.businessIdentifier=sp.businessIdentifier" +
                                                                       "   AND sm.documentIdentifierScheme=sp.documentIdentifierScheme AND sm.documentIdentifier=sp.documentIdentifier" +
                                                                       " INNER JOIN " +
                                                                       m_sTableNameE +
                                                                       " se" +
                                                                       "   ON sp.businessIdentifierScheme=se.businessIdentifierScheme AND sp.businessIdentifier=se.businessIdentifier" +
                                                                       "   AND sp.documentIdentifierScheme=se.documentIdentifierScheme AND sp.documentIdentifier=se.documentIdentifier" +
                                                                       "   AND sp.processIdentifierType=se.processIdentifierType AND sp.processIdentifier=se.processIdentifier" +
                                                                       " WHERE sm.businessIdentifierScheme=? AND sm.businessIdentifier=?",
                                                                       new ConstantPreparedStatementDataProvider (aParticipantID.getScheme (),
                                                                                                                  aParticipantID.getValue ()));
      if (aDBResult != null)
      {
        final ICommonsMap <DocTypeAndExtension, ICommonsMap <SMPProcess, ICommonsList <SMPEndpoint>>> aGrouping = new CommonsHashMap <> ();
        for (final DBResultRow aDBRow : aDBResult)
        {
          // Document type ID and extension
          final IDocumentTypeIdentifier aDocTypeID = new SimpleDocumentTypeIdentifier (aDBRow.getAsString (0),
                                                                                       aDBRow.getAsString (1));
          final String sServiceInformationExtension = aDBRow.getAsString (2);
          // Process without endpoints
          final SMPProcess aProcess = new SMPProcess (new SimpleProcessIdentifier (aDBRow.getAsString (3),
                                                                                   aDBRow.getAsString (4)),
                                                      null,
                                                      aDBRow.getAsString (5));
          // Don't add endpoint to process, because that impacts
          // SMPProcess.equals/hashcode
          final SMPEndpoint aEndpoint = new SMPEndpoint (aDBRow.getAsString (6),
                                                         aDBRow.getAsString (7),
                                                         StringHelper.getNotNull (aDBRow.getAsString (8)),
                                                         aDBRow.getAsBoolean (9,
                                                                              SMPEndpoint.DEFAULT_REQUIRES_BUSINESS_LEVEL_SIGNATURE),
                                                         _getNullIfEmpty (aDBRow.getAsString (10)),
                                                         aDBRow.getAsXMLOffsetDateTime (11),
                                                         aDBRow.getAsXMLOffsetDateTime (12),
                                                         StringHelper.getNotNull (aDBRow.getAsString (13)),
                                                         StringHelper.getNotNull (aDBRow.getAsString (14)),
                                                         StringHelper.getNotNull (aDBRow.getAsString (15)),
                                                         _getNullIfEmpty (aDBRow.getAsString (16)),
                                                         aDBRow.getAsString (17));
          aGrouping.computeIfAbsent (new DocTypeAndExtension (aDocTypeID, sServiceInformationExtension),
                                     k -> new CommonsHashMap <> ())
                   .computeIfAbsent (aProcess, k -> new CommonsArrayList <> ())
                   .add (aEndpoint);
        }

        for (final Map.Entry <DocTypeAndExtension, ICommonsMap <SMPProcess, ICommonsList <SMPEndpoint>>> aEntry : aGrouping.entrySet ())
        {
          // Flatten list
          final ICommonsList <SMPProcess> aProcesses = new CommonsArrayList <> ();
          for (final Map.Entry <SMPProcess, ICommonsList <SMPEndpoint>> aEntry2 : aEntry.getValue ().entrySet ())
          {
            final SMPProcess aProcess = aEntry2.getKey ();
            aProcess.addEndpoints (aEntry2.getValue ());
            aProcesses.add (aProcess);
          }

          final DocTypeAndExtension aDE = aEntry.getKey ();
          ret.add (new SMPServiceInformation (aParticipantID, aDE.m_aDocTypeID, aProcesses, aDE.m_sExt));
        }
      }
    }
    return ret;
  }

  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <ISMPServiceInformation> getAllSMPServiceInformationOfServiceGroup (@Nullable final IParticipantIdentifier aParticipantID)
  {
    return _getAllSMPServiceInformationOfServiceGroup (newExecutor (), aParticipantID);
  }

  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <IDocumentTypeIdentifier> getAllSMPDocumentTypesOfServiceGroup (@Nullable final IParticipantIdentifier aParticipantID)
  {
    final ICommonsList <IDocumentTypeIdentifier> ret = new CommonsArrayList <> ();
    if (aParticipantID != null)
    {
      final ICommonsList <DBResultRow> aDBResult = newExecutor ().queryAll ("SELECT sm.documentIdentifierScheme, sm.documentIdentifier" +
                                                                            " FROM " +
                                                                            m_sTableNameSM +
                                                                            " sm" +
                                                                            " WHERE sm.businessIdentifierScheme=? AND sm.businessIdentifier=?",
                                                                            new ConstantPreparedStatementDataProvider (aParticipantID.getScheme (),
                                                                                                                       aParticipantID.getValue ()));
      if (aDBResult != null)
        for (final DBResultRow aRow : aDBResult)
          ret.add (new SimpleDocumentTypeIdentifier (aRow.getAsString (0), aRow.getAsString (1)));
    }
    return ret;
  }

  @Nullable
  public ISMPServiceInformation getSMPServiceInformationOfServiceGroupAndDocumentType (@Nullable final IParticipantIdentifier aParticipantID,
                                                                                       @Nullable final IDocumentTypeIdentifier aDocTypeID)
  {
    if (aParticipantID == null)
      return null;
    if (aDocTypeID == null)
      return null;

    final ICommonsList <DBResultRow> aDBResult = newExecutor ().queryAll ("SELECT sm.extension," +
                                                                          "   sp.processIdentifierType, sp.processIdentifier, sp.extension," +
                                                                          "   se.id, se.transportProfile, se.endpointReference, se.requireBusinessLevelSignature, se.minimumAuthenticationLevel," +
                                                                          "     se.serviceActivationDate, se.serviceExpirationDate, se.certificate, se.serviceDescription," +
                                                                          "     se.technicalContactUrl, se.technicalInformationUrl, se.extension" +
                                                                          " FROM " +
                                                                          m_sTableNameSM +
                                                                          " sm" +
                                                                          " INNER JOIN " +
                                                                          m_sTableNameP +
                                                                          " sp" +
                                                                          "   ON sm.businessIdentifierScheme=sp.businessIdentifierScheme AND sm.businessIdentifier=sp.businessIdentifier" +
                                                                          "   AND sm.documentIdentifierScheme=sp.documentIdentifierScheme AND sm.documentIdentifier=sp.documentIdentifier" +
                                                                          " INNER JOIN " +
                                                                          m_sTableNameE +
                                                                          " se" +
                                                                          "   ON sp.businessIdentifierScheme=se.businessIdentifierScheme AND sp.businessIdentifier=se.businessIdentifier" +
                                                                          "   AND sp.documentIdentifierScheme=se.documentIdentifierScheme AND sp.documentIdentifier=se.documentIdentifier" +
                                                                          "   AND sp.processIdentifierType=se.processIdentifierType AND sp.processIdentifier=se.processIdentifier" +
                                                                          " WHERE sm.businessIdentifierScheme=? AND sm.businessIdentifier=? AND sm.documentIdentifierScheme=? AND sm.documentIdentifier=?",
                                                                          new ConstantPreparedStatementDataProvider (aParticipantID.getScheme (),
                                                                                                                     aParticipantID.getValue (),
                                                                                                                     aDocTypeID.getScheme (),
                                                                                                                     aDocTypeID.getValue ()));
    if (aDBResult != null && aDBResult.isNotEmpty ())
    {
      final String sServiceInformationExtension = aDBResult.getFirstOrNull ().getAsString (0);

      final ICommonsMap <SMPProcess, ICommonsList <SMPEndpoint>> aEndpoints = new CommonsHashMap <> ();
      for (final DBResultRow aDBRow : aDBResult)
      {
        // Process without endpoints as key
        final SMPProcess aProcess = new SMPProcess (new SimpleProcessIdentifier (aDBRow.getAsString (1),
                                                                                 aDBRow.getAsString (2)),
                                                    null,
                                                    aDBRow.getAsString (3));
        final SMPEndpoint aEndpoint = new SMPEndpoint (aDBRow.getAsString (4),
                                                       aDBRow.getAsString (5),
                                                       StringHelper.getNotNull (aDBRow.getAsString (6)),
                                                       aDBRow.getAsBoolean (7,
                                                                            SMPEndpoint.DEFAULT_REQUIRES_BUSINESS_LEVEL_SIGNATURE),
                                                       _getNullIfEmpty (aDBRow.getAsString (8)),
                                                       aDBRow.getAsXMLOffsetDateTime (9),
                                                       aDBRow.getAsXMLOffsetDateTime (10),
                                                       StringHelper.getNotNull (aDBRow.getAsString (11)),
                                                       StringHelper.getNotNull (aDBRow.getAsString (12)),
                                                       StringHelper.getNotNull (aDBRow.getAsString (13)),
                                                       _getNullIfEmpty (aDBRow.getAsString (14)),
                                                       aDBRow.getAsString (15));
        aEndpoints.computeIfAbsent (aProcess, k -> new CommonsArrayList <> ()).add (aEndpoint);
      }

      // Flatten list
      final ICommonsList <SMPProcess> aProcesses = new CommonsArrayList <> ();
      for (final Map.Entry <SMPProcess, ICommonsList <SMPEndpoint>> aEntry : aEndpoints.entrySet ())
      {
        final SMPProcess aProcess = aEntry.getKey ();
        aProcess.addEndpoints (aEntry.getValue ());
        aProcesses.add (aProcess);
      }
      return new SMPServiceInformation (aParticipantID, aDocTypeID, aProcesses, sServiceInformationExtension);
    }
    return null;
  }
  @Override
  public boolean containsSMPServiceInformationWithEndpoint (@Nullable final IParticipantIdentifier aParticipantID,
                                                            @Nullable final IDocumentTypeIdentifier aDocTypeID)
  {
    if (aParticipantID == null || aDocTypeID == null)
      return false;

    return newExecutor ().queryCount ("SELECT COUNT(*) FROM " +
                                      m_sTableNameE +
                                      " WHERE businessIdentifierScheme=? AND businessIdentifier=? AND documentIdentifierScheme=? AND documentIdentifier=?",
                                      new ConstantPreparedStatementDataProvider (aParticipantID.getScheme (),
                                                                                 aParticipantID.getValue (),
                                                                                 aDocTypeID.getScheme (),
                                                                                 aDocTypeID.getValue ())) > 0;
  }


  public boolean containsAnyEndpointWithTransportProfile (@Nullable final String sTransportProfileID)
  {
    if (StringHelper.isEmpty (sTransportProfileID))
      return false;

    final long nCount = newExecutor ().queryCount ("SELECT COUNT(*) FROM " +
                                                   m_sTableNameE +
                                                   " WHERE transportProfile=?",
                                                   new ConstantPreparedStatementDataProvider (sTransportProfileID));
    return nCount > 0;
  }

  @Nonnegative
  public long getEndpointCount ()
  {
    return newExecutor ().queryCount ("SELECT COUNT(*) FROM " + m_sTableNameE);
  }

  @NonNull
  @ReturnsMutableCopy
  public ICommonsMap <String, IEndpointUsageInfo> getEndpointURLUsageMap ()
  {
    final ICommonsMap <String, IEndpointUsageInfo> ret = new CommonsHashMap <> ();
    final ICommonsList <DBResultRow> aDBResult = newExecutor ().queryAll ("SELECT endpointReference, businessIdentifierScheme, businessIdentifier FROM " +
                                                                          m_sTableNameE +
                                                                          " WHERE endpointReference IS NOT NULL");
    if (aDBResult != null)
      for (final DBResultRow aRow : aDBResult)
      {
        final String sURL = aRow.getAsString (0);
        if (StringHelper.isNotEmpty (sURL))
        {
          final String sServiceGroupID = CIdentifier.getURIEncoded (aRow.getAsString (1), aRow.getAsString (2));

          final IEndpointUsageInfo aInfo = ret.computeIfAbsent (sURL, k -> new EndpointUsageInfo ());
          ((EndpointUsageInfo) aInfo).incrementForServiceGroupID (sServiceGroupID);
        }
      }
    return ret;
  }

  @NonNull
  @ReturnsMutableCopy
  public ICommonsMap <String, IEndpointUsageInfo> getEndpointCertificateUsageMap ()
  {
    final ICommonsMap <String, IEndpointUsageInfo> ret = new CommonsHashMap <> ();
    final ICommonsList <DBResultRow> aDBResult = newExecutor ().queryAll ("SELECT certificate, businessIdentifierScheme, businessIdentifier FROM " +
                                                                          m_sTableNameE);
    if (aDBResult != null)
      for (final DBResultRow aRow : aDBResult)
      {
        final String sNormalizedCert = SMPCertificateHelper.getNormalizedCert (aRow.getAsString (0));
        final String sServiceGroupID = CIdentifier.getURIEncoded (aRow.getAsString (1), aRow.getAsString (2));

        final IEndpointUsageInfo aInfo = ret.computeIfAbsent (sNormalizedCert, k -> new EndpointUsageInfo ());
        ((EndpointUsageInfo) aInfo).incrementForServiceGroupID (sServiceGroupID);
      }
    return ret;
  }

  @Nonnegative
  public long updateAllEndpointURLs (@Nullable final IParticipantIdentifier aServiceGroupID,
                                     @NonNull final String sOldURL,
                                     @NonNull final String sNewURL)
  {
    ValueEnforcer.notNull (sOldURL, "OldURL");
    ValueEnforcer.notNull (sNewURL, "NewURL");

    if (aServiceGroupID != null)
    {
      return _updateEndpointsAndLastModification ("endpointReference=?",
                                                  new CommonsArrayList <> (sNewURL),
                                                  "endpointReference=? AND businessIdentifierScheme=? AND businessIdentifier=?",
                                                  new CommonsArrayList <> (sOldURL,
                                                                           aServiceGroupID.getScheme (),
                                                                           aServiceGroupID.getValue ()));
    }
    return _updateEndpointsAndLastModification ("endpointReference=?",
                                                new CommonsArrayList <> (sNewURL),
                                                "endpointReference=?",
                                                new CommonsArrayList <> (sOldURL));
  }

  @Nonnegative
  public long updateAllEndpointCertificates (@NonNull final String sOldCert, @NonNull final String sNewCert)
  {
    ValueEnforcer.notNull (sOldCert, "OldCert");
    ValueEnforcer.notNull (sNewCert, "NewCert");

    final String sOldCertNormalized = SMPCertificateHelper.getNormalizedCert (sOldCert);

    final Wrapper <Long> ret = new Wrapper <> (Long.valueOf (0));
    final DBExecutor aExecutor = newExecutor ();
    final ESuccess eSuccess = aExecutor.performInTransaction (() -> {
      // Get all certificate values. The comparison is done here and each endpoint is updated by ID,
      // because Oracle and DB2 cannot use a CLOB column in DISTINCT or in a "=" comparison
      final ICommonsList <DBResultRow> aDBResult = aExecutor.queryAll ("SELECT id, certificate, businessIdentifierScheme, businessIdentifier FROM " +
                                                                       m_sTableNameE +
                                                                       " WHERE certificate IS NOT NULL");
      long nEndpointsChanged = 0;
      if (aDBResult != null)
      {
        // Scheme and value of all affected participants
        final ICommonsOrderedSet <String> aChangedPIDs = new CommonsLinkedHashSet <> ();
        for (final DBResultRow aRow : aDBResult)
        {
          final String sStoredCert = aRow.getAsString (1);
          if (StringHelper.isNotEmpty (sStoredCert))
          {
            final String sStoredCertNormalized = SMPCertificateHelper.getNormalizedCert (sStoredCert);
            if (sOldCertNormalized.equals (sStoredCertNormalized))
            {
              final long nCount = aExecutor.insertOrUpdateOrDelete ("UPDATE " +
                                                                    m_sTableNameE +
                                                                    " SET certificate=? WHERE id=?",
                                                                    new ConstantPreparedStatementDataProvider (sNewCert,
                                                                                                               aRow.getAsString (0)));
              if (nCount > 0)
              {
                nEndpointsChanged += nCount;
                if (aChangedPIDs.add (CIdentifier.getURIEncoded (aRow.getAsString (2), aRow.getAsString (3))))
                  SMPServiceGroupManagerJDBC.updateLastModification (aExecutor,
                                                                     m_sTableNameSG,
                                                                     aRow.getAsString (2),
                                                                     aRow.getAsString (3),
                                                                     SMPMetaManager.getTimestampMgr ().getCurrentDateTimeUTC ());
              }
            }
          }
        }
      }
      ret.set (Long.valueOf (nEndpointsChanged));
    });
    if (eSuccess.isFailure ())
      return 0;
    return ret.get ().longValue ();
  }

  @NonNull
  @ReturnsMutableCopy
  public ICommonsMap <String, IEndpointUsageInfo> getEndpointTechnicalContactUrlUsageMap ()
  {
    final ICommonsMap <String, IEndpointUsageInfo> ret = new CommonsHashMap <> ();
    final ICommonsList <DBResultRow> aDBResult = newExecutor ().queryAll ("SELECT technicalContactUrl, businessIdentifierScheme, businessIdentifier FROM " +
                                                                          m_sTableNameE +
                                                                          " WHERE technicalContactUrl IS NOT NULL");
    if (aDBResult != null)
      for (final DBResultRow aRow : aDBResult)
      {
        final String sURL = aRow.getAsString (0);
        if (StringHelper.isNotEmpty (sURL))
        {
          final String sServiceGroupID = CIdentifier.getURIEncoded (aRow.getAsString (1), aRow.getAsString (2));

          final IEndpointUsageInfo aInfo = ret.computeIfAbsent (sURL, k -> new EndpointUsageInfo ());
          ((EndpointUsageInfo) aInfo).incrementForServiceGroupID (sServiceGroupID);
        }
      }
    return ret;
  }

  @Nonnegative
  public long updateAllEndpointTechnicalContactUrls (@Nullable final IParticipantIdentifier aServiceGroupID,
                                                     @NonNull final String sOldURL,
                                                     @NonNull final String sNewURL)
  {
    ValueEnforcer.notNull (sOldURL, "OldURL");
    ValueEnforcer.notNull (sNewURL, "NewURL");

    if (aServiceGroupID != null)
    {
      return _updateEndpointsAndLastModification ("technicalContactUrl=?",
                                                  new CommonsArrayList <> (sNewURL),
                                                  "technicalContactUrl=? AND businessIdentifierScheme=? AND businessIdentifier=?",
                                                  new CommonsArrayList <> (sOldURL,
                                                                           aServiceGroupID.getScheme (),
                                                                           aServiceGroupID.getValue ()));
    }
    return _updateEndpointsAndLastModification ("technicalContactUrl=?",
                                                new CommonsArrayList <> (sNewURL),
                                                "technicalContactUrl=?",
                                                new CommonsArrayList <> (sOldURL));
  }

  @NonNull
  @ReturnsMutableCopy
  public ICommonsMap <String, IEndpointUsageInfo> getEndpointDocumentTypeUsageMap ()
  {
    final ICommonsMap <String, IEndpointUsageInfo> ret = new CommonsHashMap <> ();
    final ICommonsList <DBResultRow> aDBResult = newExecutor ().queryAll ("SELECT documentIdentifierScheme, documentIdentifier, businessIdentifierScheme, businessIdentifier FROM " +
                                                                          m_sTableNameE);
    if (aDBResult != null)
      for (final DBResultRow aRow : aDBResult)
      {
        final String sDocTypeID = CIdentifier.getURIEncoded (aRow.getAsString (0), aRow.getAsString (1));
        final String sServiceGroupID = CIdentifier.getURIEncoded (aRow.getAsString (2), aRow.getAsString (3));

        final IEndpointUsageInfo aInfo = ret.computeIfAbsent (sDocTypeID, k -> new EndpointUsageInfo ());
        ((EndpointUsageInfo) aInfo).incrementForServiceGroupID (sServiceGroupID);
      }
    return ret;
  }

  @Nonnegative
  public long updateAllEndpointServiceValidity (@NonNull final IDocumentTypeIdentifier aDocTypeID,
                                                @Nullable final IParticipantIdentifier aServiceGroupID,
                                                final boolean bChangeActivation,
                                                @Nullable final XMLOffsetDateTime aNewActivation,
                                                final boolean bChangeExpiration,
                                                @Nullable final XMLOffsetDateTime aNewExpiration)
  {
    ValueEnforcer.notNull (aDocTypeID, "DocTypeID");
    ValueEnforcer.isTrue (bChangeActivation || bChangeExpiration, "At least one date must be changed");

    final ICommonsList <Object> aSetParams = new CommonsArrayList <> ();
    final StringBuilder aSet = new StringBuilder ();
    if (bChangeActivation)
    {
      aSet.append ("serviceActivationDate=?");
      aSetParams.add (DBValueHelper.toTimestamp (aNewActivation));
    }
    if (bChangeExpiration)
    {
      if (bChangeActivation)
        aSet.append (", ");
      aSet.append ("serviceExpirationDate=?");
      aSetParams.add (DBValueHelper.toTimestamp (aNewExpiration));
    }
    final ICommonsList <Object> aWhereParams = new CommonsArrayList <> ();
    final StringBuilder aWhere = new StringBuilder ("documentIdentifierScheme=? AND documentIdentifier=?");
    aWhereParams.add (aDocTypeID.getScheme ());
    aWhereParams.add (aDocTypeID.getValue ());
    if (aServiceGroupID != null)
    {
      aWhere.append (" AND businessIdentifierScheme=? AND businessIdentifier=?");
      aWhereParams.add (aServiceGroupID.getScheme ());
      aWhereParams.add (aServiceGroupID.getValue ());
    }
    return _updateEndpointsAndLastModification (aSet.toString (), aSetParams, aWhere.toString (), aWhereParams);
  }
}
