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
package com.helger.phoss.smp.backend.mongodb.mgr;

import org.bson.Document;
import org.bson.conversions.Bson;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.Nonempty;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.log.LogEscapeHelper;
import com.helger.peppolid.IDocumentTypeIdentifier;
import com.helger.peppolid.IIdentifier;
import com.helger.peppolid.IParticipantIdentifier;
import com.helger.peppolid.IProcessIdentifier;
import com.helger.phoss.smp.backend.mongodb.MongoClientSingleton;
import com.helger.phoss.smp.domain.SMPMetaManager;
import com.mongodb.WriteConcern;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.IndexOptions;

/**
 * Abstract base class for MongoDB backends
 *
 * @author Philip Helger
 */
public abstract class AbstractManagerMongoDB
{
  /**
   * The name of the MongoDB internal primary key field. The MongoDB Java driver has no public
   * constant for it - the only one it has is package private.
   *
   * @since 8.3.0
   */
  protected static final String BSON_MONGO_ID = "_id";

  private static final Logger LOGGER = LoggerFactory.getLogger (AbstractManagerMongoDB.class);

  private static final String BSON_SCHEME = "scheme";
  private static final String BSON_VALUE = "value";

  private final String m_sCollectionName;
  private final MongoCollection <Document> m_aCollection;

  public AbstractManagerMongoDB (@NonNull @Nonempty final String sCollectionName)
  {
    ValueEnforcer.notNull (sCollectionName, "CollectionName");
    m_sCollectionName = sCollectionName;
    m_aCollection = MongoClientSingleton.getInstance ()
                                        .getCollection (sCollectionName)
                                        .withWriteConcern (WriteConcern.MAJORITY.withJournal (Boolean.TRUE));
  }

  /**
   * @return The name of the collection as provided in the constructor. Neither <code>null</code>
   *         nor empty.
   */
  @NonNull
  @Nonempty
  public final String getCollectionName ()
  {
    return m_sCollectionName;
  }

  @NonNull
  public final MongoCollection <Document> getCollection ()
  {
    return m_aCollection;
  }

  /**
   * Create an index on the collection of this manager, unless the SMP runs in read-only mode. In
   * read-only mode the backend must not be modified, so the indexes are expected to be created by a
   * writable SMP instance on the same database.
   *
   * @param aKeys
   *        The index keys. May not be <code>null</code>.
   * @see SMPMetaManager#isReadOnly()
   * @since 8.8.0
   */
  protected final void createIndexUnlessReadOnly (@NonNull final Bson aKeys)
  {
    if (!SMPMetaManager.isReadOnly ())
      m_aCollection.createIndex (aKeys);
  }

  /**
   * Create an index with specific options on the collection of this manager, unless the SMP runs in
   * read-only mode. In read-only mode the backend must not be modified, so the indexes are expected
   * to be created by a writable SMP instance on the same database.
   *
   * @param aKeys
   *        The index keys. May not be <code>null</code>.
   * @param aIndexOptions
   *        The index options, e.g. to create a unique index. May not be <code>null</code>.
   * @see SMPMetaManager#isReadOnly()
   * @since 8.9.0
   */
  protected final void createIndexUnlessReadOnly (@NonNull final Bson aKeys, @NonNull final IndexOptions aIndexOptions)
  {
    if (!SMPMetaManager.isReadOnly ())
      m_aCollection.createIndex (aKeys, aIndexOptions);
  }

  @NonNull
  @ReturnsMutableCopy
  public static Document toBson (@NonNull final IIdentifier aValue)
  {
    return new Document ().append (BSON_SCHEME, aValue.getScheme ()).append (BSON_VALUE, aValue.getValue ());
  }

  @Nullable
  @ReturnsMutableCopy
  public static IDocumentTypeIdentifier toDocumentTypeID (@Nullable final Document aDoc)
  {
    if (aDoc == null)
      return null;
    final String sScheme = aDoc.getString (BSON_SCHEME);
    final String sValue = aDoc.getString (BSON_VALUE);
    final var ret = SMPMetaManager.getIdentifierFactory ().createDocumentTypeIdentifier (sScheme, sValue);
    if (ret == null)
      LOGGER.warn ("Failed to parse '" +
                   LogEscapeHelper.getEscaped (sScheme) +
                   "' and '" +
                   LogEscapeHelper.getEscaped (sValue) +
                   "' to a document type ID");
    return ret;
  }

  @Nullable
  @ReturnsMutableCopy
  public static IParticipantIdentifier toParticipantID (@Nullable final Document aDoc)
  {
    if (aDoc == null)
      return null;
    final String sScheme = aDoc.getString (BSON_SCHEME);
    final String sValue = aDoc.getString (BSON_VALUE);
    final var ret = SMPMetaManager.getIdentifierFactory ().createParticipantIdentifier (sScheme, sValue);
    if (ret == null)
      LOGGER.warn ("Failed to parse '" +
                   LogEscapeHelper.getEscaped (sScheme) +
                   "' and '" +
                   LogEscapeHelper.getEscaped (sValue) +
                   "' to a participant ID");
    return ret;
  }

  @Nullable
  @ReturnsMutableCopy
  public static IProcessIdentifier toProcessID (@Nullable final Document aDoc)
  {
    if (aDoc == null)
      return null;
    final String sScheme = aDoc.getString (BSON_SCHEME);
    final String sValue = aDoc.getString (BSON_VALUE);
    final var ret = SMPMetaManager.getIdentifierFactory ().createProcessIdentifier (sScheme, sValue);
    if (ret == null)
      LOGGER.warn ("Failed to parse '" +
                   LogEscapeHelper.getEscaped (sScheme) +
                   "' and '" +
                   LogEscapeHelper.getEscaped (sValue) +
                   "' to a process ID");
    return ret;
  }
}
