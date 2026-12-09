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
package com.helger.phoss.smp.backend.mongodb.security;

import java.util.Date;

import org.bson.Document;
import org.bson.conversions.Bson;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.Nonempty;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.annotation.style.ReturnsMutableObject;
import com.helger.base.callback.CallbackList;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.equals.EqualsHelper;
import com.helger.base.state.EChange;
import com.helger.base.string.StringHelper;
import com.helger.collection.commons.CommonsLinkedHashMap;
import com.helger.collection.commons.ICommonsOrderedMap;
import com.helger.phoss.smp.backend.mongodb.mgr.AbstractManagerMongoDB;
import com.helger.phoss.smp.domain.SMPMetaManager;
import com.helger.photon.audit.AuditHelper;
import com.helger.photon.security.object.BusinessObjectHelper;
import com.helger.photon.security.user.IUserManager;
import com.helger.photon.security.usersettings.IUserSettingsManager;
import com.helger.photon.security.usersettings.IUserSettingsModificationCallback;
import com.helger.photon.security.usersettings.UserSettings;
import com.helger.photon.security.usersettings.UserSettingsHelper;
import com.helger.typeconvert.impl.TypeConverter;
import com.mongodb.MongoException;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import com.mongodb.client.model.Sorts;
import com.mongodb.client.model.UpdateOptions;
import com.mongodb.client.model.Updates;
import com.mongodb.client.result.DeleteResult;
import com.mongodb.client.result.UpdateResult;

/**
 * MongoDB based implementation of {@link IUserSettingsManager}. It has the same semantics as the
 * XML based <code>UserSettingsManager</code> and the JDBC based <code>UserSettingsManagerJDBC</code>
 * of ph-oton.<br>
 * Document layout: every setting is a separate document in the collection
 * {@value #USER_SETTINGS_COLLECTION_NAME} with the fields <code>userid</code>, <code>key</code>,
 * <code>value</code>, <code>lastmoddt</code> and <code>lastmoduserid</code>. This mirrors the
 * <code>secusersetting</code> table of the SQL backend and was chosen over a single document per
 * user (with all settings in an embedded map), because:
 * <ul>
 * <li>a single setting can be changed or removed atomically, without reading and rewriting the
 * other settings of the same user, so parallel modifications of different settings of the same
 * user cannot overwrite each other;</li>
 * <li>setting keys may contain dots, which would need escaping when used as field names of an
 * embedded document;</li>
 * <li>the size of all settings of one user is not limited by the maximum BSON document size of
 * 16 MiB - each value is limited to {@link UserSettingsHelper#SETTING_VALUE_MAX_LENGTH}
 * characters, which take at most 12 MiB in UTF-8.</li>
 * </ul>
 * The unique compound index on <code>(userid, key)</code> guarantees that there is at most one
 * document per user and key, and because it starts with <code>userid</code> it also serves the
 * lookup and removal of all settings of one user.<br>
 * Setting keys are always stored in their unified form (trimmed, lower case ASCII - see
 * {@link UserSettingsHelper#getUnifiedKey(String)}).
 *
 * @author Philip Helger
 * @since 8.9.0
 */
public class UserSettingsManagerMongoDB extends AbstractManagerMongoDB implements IUserSettingsManager
{
  public static final String USER_SETTINGS_COLLECTION_NAME = "user-settings";

  private static final Logger LOGGER = LoggerFactory.getLogger (UserSettingsManagerMongoDB.class);

  private static final String BSON_USER_ID = "userid";
  private static final String BSON_KEY = "key";
  private static final String BSON_VALUE = "value";
  private static final String BSON_LAST_MOD_TIME = "lastmoddt";
  private static final String BSON_LAST_MOD_USER_ID = "lastmoduserid";

  private final IUserManager m_aUserMgr;
  private final CallbackList <IUserSettingsModificationCallback> m_aCallbacks = new CallbackList <> ();

  public UserSettingsManagerMongoDB (@NonNull final IUserManager aUserMgr)
  {
    super (USER_SETTINGS_COLLECTION_NAME);
    ValueEnforcer.notNull (aUserMgr, "UserMgr");
    m_aUserMgr = aUserMgr;
    createIndexUnlessReadOnly (Indexes.ascending (BSON_USER_ID, BSON_KEY), new IndexOptions ().unique (true));
  }

  @NonNull
  @ReturnsMutableObject
  public final CallbackList <IUserSettingsModificationCallback> userSettingsModificationCallbacks ()
  {
    return m_aCallbacks;
  }

  @NonNull
  private static Bson _whereUserID (@NonNull final String sUserID)
  {
    return Filters.eq (BSON_USER_ID, sUserID);
  }

  @NonNull
  private static Bson _whereUserIDAndKey (@NonNull final String sUserID, @NonNull final String sKey)
  {
    return Filters.and (Filters.eq (BSON_USER_ID, sUserID), Filters.eq (BSON_KEY, sKey));
  }

  @NonNull
  private static String _getValue (@NonNull final Document aDoc)
  {
    // An existing setting always has a non-null value
    return StringHelper.getNotNull (aDoc.getString (BSON_VALUE));
  }

  @Nullable
  private String _getUserSetting (@NonNull final String sUserID, @NonNull final String sKey)
  {
    final Document aDoc = getCollection ().find (_whereUserIDAndKey (sUserID, sKey)).first ();
    return aDoc == null ? null : _getValue (aDoc);
  }

  @Nullable
  public String getUserSetting (@Nullable final String sUserID, @Nullable final String sRawKey)
  {
    final String sKey = UserSettingsHelper.getUnifiedKey (sRawKey);
    if (StringHelper.isEmpty (sUserID) || sKey == null)
      return null;

    return _getUserSetting (sUserID, sKey);
  }

  @NonNull
  @ReturnsMutableCopy
  public ICommonsOrderedMap <String, String> getAllUserSettings (@Nullable final String sUserID)
  {
    final ICommonsOrderedMap <String, String> ret = new CommonsLinkedHashMap <> ();
    if (StringHelper.isNotEmpty (sUserID))
    {
      getCollection ().find (_whereUserID (sUserID))
                      .sort (Sorts.ascending (BSON_KEY))
                      .forEach (x -> ret.put (x.getString (BSON_KEY), _getValue (x)));
    }
    return ret;
  }

  @NonNull
  public EChange setUserSetting (@Nullable final String sUserID,
                                 @NonNull @Nonempty final String sRawKey,
                                 @Nullable final String sValue)
  {
    final String sKey = UserSettingsHelper.getUnifiedKeyOrThrow (sRawKey);

    if (sValue == null)
      return removeUserSetting (sUserID, sKey);

    ValueEnforcer.isTrue (() -> sValue.length () <= UserSettingsHelper.SETTING_VALUE_MAX_LENGTH,
                          () -> "The value of user setting '" +
                                sKey +
                                "' may not be longer than " +
                                UserSettingsHelper.SETTING_VALUE_MAX_LENGTH +
                                " characters but has " +
                                sValue.length () +
                                " characters");

    if (StringHelper.isEmpty (sUserID) || m_aUserMgr.getUserOfID (sUserID) == null)
    {
      AuditHelper.onAuditModifyFailure (UserSettings.OT, "set", sUserID, sKey, "no-such-user");
      return EChange.UNCHANGED;
    }

    UpdateResult aUR;
    try
    {
      final String sOldValue = _getUserSetting (sUserID, sKey);
      if (EqualsHelper.equals (sOldValue, sValue))
        return EChange.UNCHANGED;

      // Create or update
      final Date aLastModDT = TypeConverter.convert (SMPMetaManager.getTimestampMgr ().getCurrentLocalDateTime (),
                                                     Date.class);
      aUR = getCollection ().updateOne (_whereUserIDAndKey (sUserID, sKey),
                                        Updates.combine (Updates.set (BSON_VALUE, sValue),
                                                         Updates.set (BSON_LAST_MOD_TIME, aLastModDT),
                                                         Updates.set (BSON_LAST_MOD_USER_ID,
                                                                      BusinessObjectHelper.getUserIDOrFallback ())),
                                        new UpdateOptions ().upsert (true));
    }
    catch (final MongoException ex)
    {
      LOGGER.error ("Failed to set user setting '" + sKey + "' of user '" + sUserID + "'", ex);
      aUR = null;
    }
    if (aUR == null || !aUR.wasAcknowledged ())
    {
      // DB error
      AuditHelper.onAuditModifyFailure (UserSettings.OT, "set", sUserID, sKey, sValue, "database-error");
      return EChange.UNCHANGED;
    }
    if (aUR.getModifiedCount () == 0 && aUR.getUpsertedId () == null)
      return EChange.UNCHANGED;

    AuditHelper.onAuditModifySuccess (UserSettings.OT, "set", sUserID, sKey, sValue);

    // Execute callback as the very last action
    m_aCallbacks.forEach (aCB -> aCB.onUserSettingChanged (sUserID, sKey, sValue));

    return EChange.CHANGED;
  }

  @NonNull
  public EChange removeUserSetting (@Nullable final String sUserID, @Nullable final String sRawKey)
  {
    final String sKey = UserSettingsHelper.getUnifiedKey (sRawKey);
    if (StringHelper.isEmpty (sUserID) || sKey == null)
      return EChange.UNCHANGED;

    DeleteResult aDR;
    try
    {
      aDR = getCollection ().deleteOne (_whereUserIDAndKey (sUserID, sKey));
    }
    catch (final MongoException ex)
    {
      LOGGER.error ("Failed to remove user setting '" + sKey + "' of user '" + sUserID + "'", ex);
      aDR = null;
    }
    if (aDR == null || !aDR.wasAcknowledged ())
    {
      // DB error
      AuditHelper.onAuditModifyFailure (UserSettings.OT, "remove", sUserID, sKey, "database-error");
      return EChange.UNCHANGED;
    }
    if (aDR.getDeletedCount () == 0)
      return EChange.UNCHANGED;

    AuditHelper.onAuditModifySuccess (UserSettings.OT, "remove", sUserID, sKey);

    // Execute callback as the very last action
    m_aCallbacks.forEach (aCB -> aCB.onUserSettingRemoved (sUserID, sKey));

    return EChange.CHANGED;
  }

  @NonNull
  public EChange removeAllUserSettings (@Nullable final String sUserID)
  {
    if (StringHelper.isEmpty (sUserID))
      return EChange.UNCHANGED;

    DeleteResult aDR;
    try
    {
      aDR = getCollection ().deleteMany (_whereUserID (sUserID));
    }
    catch (final MongoException ex)
    {
      LOGGER.error ("Failed to remove all user settings of user '" + sUserID + "'", ex);
      aDR = null;
    }
    if (aDR == null || !aDR.wasAcknowledged ())
    {
      // DB error
      AuditHelper.onAuditModifyFailure (UserSettings.OT, "remove-all", sUserID, "database-error");
      return EChange.UNCHANGED;
    }
    if (aDR.getDeletedCount () == 0)
      return EChange.UNCHANGED;

    AuditHelper.onAuditModifySuccess (UserSettings.OT, "remove-all", sUserID);

    // Execute callback as the very last action
    m_aCallbacks.forEach (aCB -> aCB.onAllUserSettingsRemoved (sUserID));

    return EChange.CHANGED;
  }
}
