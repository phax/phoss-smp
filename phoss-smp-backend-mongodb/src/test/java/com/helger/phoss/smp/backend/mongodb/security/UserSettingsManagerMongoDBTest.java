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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

import org.jspecify.annotations.NonNull;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TestRule;

import com.helger.phoss.smp.backend.mongodb.SMPServerMongoDBTestRule;
import com.helger.photon.security.mgr.PhotonSecurityManager;
import com.helger.photon.security.user.IUser;
import com.helger.photon.security.user.IUserManager;
import com.helger.photon.security.usersettings.IUserSettingsManager;
import com.helger.photon.security.usersettings.IUserSettingsModificationCallback;
import com.helger.photon.security.usersettings.UserSettingsHelper;

/**
 * Test class for class {@link UserSettingsManagerMongoDB}.
 *
 * @author Philip Helger
 */
public final class UserSettingsManagerMongoDBTest
{
  @Rule
  public final TestRule m_aRule = new SMPServerMongoDBTestRule ();

  @NonNull
  private static IUser _createUser (@NonNull final IUserManager aUserMgr)
  {
    final IUser aUser = aUserMgr.createNewUser ("UserSettingsTestUser",
                                                "test@usersettings.test",
                                                "im a super secure password",
                                                "First Name",
                                                "Last Name",
                                                "Description",
                                                Locale.GERMAN,
                                                null,
                                                false);
    assertNotNull (aUser);
    return aUser;
  }

  @Test
  public void testBasic ()
  {
    final IUserManager aUserMgr = PhotonSecurityManager.getUserMgr ();
    final IUserSettingsManager aMgr = PhotonSecurityManager.getUserSettingsMgr ();
    assertTrue (aMgr instanceof UserSettingsManagerMongoDB);

    final IUser aUser = _createUser (aUserMgr);
    final String sUserID = aUser.getID ();
    try
    {
      final AtomicInteger aChanged = new AtomicInteger (0);
      final AtomicInteger aRemoved = new AtomicInteger (0);
      final AtomicInteger aAllRemoved = new AtomicInteger (0);
      aMgr.userSettingsModificationCallbacks ().add (new IUserSettingsModificationCallback ()
      {
        @Override
        public void onUserSettingChanged (@NonNull final String sCBUserID,
                                          @NonNull final String sKey,
                                          @NonNull final String sNewValue)
        {
          aChanged.incrementAndGet ();
        }

        @Override
        public void onUserSettingRemoved (@NonNull final String sCBUserID, @NonNull final String sKey)
        {
          aRemoved.incrementAndGet ();
        }

        @Override
        public void onAllUserSettingsRemoved (@NonNull final String sCBUserID)
        {
          aAllRemoved.incrementAndGet ();
        }
      });

      assertNull (aMgr.getUserSetting (sUserID, "help"));
      assertTrue (aMgr.getAllUserSettings (sUserID).isEmpty ());
      assertFalse (aMgr.getUserSettingAsBoolean (sUserID, "help", false));
      assertTrue (aMgr.getUserSettingAsBoolean (sUserID, "help", true));

      // Set
      assertTrue (aMgr.setUserSetting (sUserID, "help", "true").isChanged ());
      assertEquals ("true", aMgr.getUserSetting (sUserID, "help"));
      assertTrue (aMgr.getUserSettingAsBoolean (sUserID, "help", false));
      assertEquals (1, aChanged.get ());

      // Same value again
      assertTrue (aMgr.setUserSetting (sUserID, "help", "true").isUnchanged ());
      assertEquals (1, aChanged.get ());

      // Update value
      assertTrue (aMgr.setUserSetting (sUserID, "help", "false").isChanged ());
      assertEquals ("false", aMgr.getUserSetting (sUserID, "help"));
      assertEquals (2, aChanged.get ());

      // Second setting, sorted by key
      assertTrue (aMgr.setUserSetting (sUserID, "a.pagesize", "50").isChanged ());
      assertEquals (50, aMgr.getUserSettingAsInt (sUserID, "a.pagesize", 10));
      assertEquals ("[a.pagesize, help]", aMgr.getAllUserSettings (sUserID).keySet ().toString ());
      assertEquals (3, aChanged.get ());

      // Empty value is a value
      assertTrue (aMgr.setUserSetting (sUserID, "empty", "").isChanged ());
      assertEquals ("", aMgr.getUserSetting (sUserID, "empty"));
      assertTrue (aMgr.setUserSetting (sUserID, "empty", "").isUnchanged ());

      // Unknown user
      assertTrue (aMgr.setUserSetting ("does-not-exist", "help", "true").isUnchanged ());
      assertTrue (aMgr.setUserSetting (null, "help", "true").isUnchanged ());
      assertTrue (aMgr.setUserSetting ("", "help", "true").isUnchanged ());
      assertNull (aMgr.getUserSetting ("does-not-exist", "help"));
      assertNull (aMgr.getUserSetting (null, "help"));
      assertTrue (aMgr.getAllUserSettings (null).isEmpty ());

      // Remove one
      assertTrue (aMgr.removeUserSetting (sUserID, "help").isChanged ());
      assertTrue (aMgr.removeUserSetting (sUserID, "help").isUnchanged ());
      assertNull (aMgr.getUserSetting (sUserID, "help"));
      assertEquals (1, aRemoved.get ());

      // Remove via null value
      assertTrue (aMgr.setUserSetting (sUserID, "a.pagesize", null).isChanged ());
      assertTrue (aMgr.setUserSetting (sUserID, "empty", null).isChanged ());
      assertTrue (aMgr.getAllUserSettings (sUserID).isEmpty ());
      assertEquals (3, aRemoved.get ());

      // Remove all
      assertTrue (aMgr.setUserSetting (sUserID, "a", "1").isChanged ());
      assertTrue (aMgr.setUserSetting (sUserID, "b", "2").isChanged ());
      assertTrue (aMgr.removeAllUserSettings (sUserID).isChanged ());
      assertTrue (aMgr.removeAllUserSettings (sUserID).isUnchanged ());
      assertTrue (aMgr.removeAllUserSettings (null).isUnchanged ());
      assertTrue (aMgr.getAllUserSettings (sUserID).isEmpty ());
      assertEquals (1, aAllRemoved.get ());
    }
    finally
    {
      aMgr.removeAllUserSettings (sUserID);
      ((UserManagerMongoDB) aUserMgr).internalDeleteUserNotRecoverable (sUserID);
    }
  }

  @Test
  public void testKeysAndValues ()
  {
    final IUserManager aUserMgr = PhotonSecurityManager.getUserMgr ();
    final IUserSettingsManager aMgr = PhotonSecurityManager.getUserSettingsMgr ();

    final IUser aUser = _createUser (aUserMgr);
    final String sUserID = aUser.getID ();
    try
    {
      // Keys are case insensitive and trimmed
      assertTrue (aMgr.setUserSetting (sUserID, " UI.Help ", "true").isChanged ());
      assertEquals ("true", aMgr.getUserSetting (sUserID, "ui.help"));
      assertEquals ("true", aMgr.getUserSetting (sUserID, "UI.HELP"));
      assertEquals ("[ui.help]", aMgr.getAllUserSettings (sUserID).keySet ().toString ());
      assertTrue (aMgr.setUserSetting (sUserID, "ui.HELP", "true").isUnchanged ());
      assertTrue (aMgr.setUserSetting (sUserID, "ui.HELP", "false").isChanged ());
      assertEquals (1, aMgr.getAllUserSettings (sUserID).size ());

      // Invalid keys
      for (final String sKey : new String [] { "", " ", "a..b", "1a", "a b", "ä" })
      {
        try
        {
          aMgr.setUserSetting (sUserID, sKey, "v");
          fail ("Key '" + sKey + "' should be invalid");
        }
        catch (final IllegalArgumentException ex)
        {
          // expected
        }
        // Reads and removals don't throw
        assertNull (aMgr.getUserSetting (sUserID, sKey));
        assertTrue (aMgr.removeUserSetting (sUserID, sKey).isUnchanged ());
      }
      assertNull (aMgr.getUserSetting (sUserID, null));
      assertTrue (aMgr.removeUserSetting (sUserID, null).isUnchanged ());

      // Settings survive the soft deletion of the user
      assertTrue (aUserMgr.deleteUser (sUserID).isChanged ());
      assertEquals ("false", aMgr.getUserSetting (sUserID, "ui.help"));
      assertTrue (aMgr.setUserSetting (sUserID, "ui.help", "true").isChanged ());
      assertTrue (aUserMgr.undeleteUser (sUserID).isChanged ());
      assertEquals ("true", aMgr.getUserSetting (sUserID, "ui.help"));

      // Value length
      final String sMax = "x".repeat (UserSettingsHelper.SETTING_VALUE_MAX_LENGTH);
      assertTrue (aMgr.setUserSetting (sUserID, "big", sMax).isChanged ());
      assertEquals (sMax, aMgr.getUserSetting (sUserID, "big"));
      try
      {
        aMgr.setUserSetting (sUserID, "big", sMax + "y");
        fail ("Value is too long");
      }
      catch (final IllegalArgumentException ex)
      {
        // expected
      }
      assertEquals (sMax, aMgr.getUserSetting (sUserID, "big"));
    }
    finally
    {
      aMgr.removeAllUserSettings (sUserID);
      ((UserManagerMongoDB) aUserMgr).internalDeleteUserNotRecoverable (sUserID);
    }
  }
}
