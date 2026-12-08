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
package com.helger.phoss.smp.backend.mongodb;

import org.jspecify.annotations.NonNull;

import com.helger.phoss.smp.backend.mongodb.audit.AuditManagerMongoDB;
import com.helger.phoss.smp.backend.mongodb.security.RoleManagerMongoDB;
import com.helger.phoss.smp.backend.mongodb.security.UserGroupManagerMongoDB;
import com.helger.phoss.smp.backend.mongodb.security.UserManagerMongoDB;
import com.helger.phoss.smp.backend.mongodb.security.UserSettingsManagerMongoDB;
import com.helger.phoss.smp.backend.mongodb.security.UserTokenManagerMongoDB;
import com.helger.photon.audit.IAuditManager;
import com.helger.photon.security.mgr.PhotonSecurityManager;
import com.helger.photon.security.role.IRoleManager;
import com.helger.photon.security.token.user.IUserTokenManager;
import com.helger.photon.security.user.IUserManager;
import com.helger.photon.security.usergroup.IUserGroupManager;
import com.helger.photon.security.usersettings.IUserSettingsManager;

/**
 * A MongoDB based implementation of PhotonSecurityManager.IFactory.
 *
 * @author Philip Helger
 */
public final class PhotonSecurityManagerFactoryMongoDB implements PhotonSecurityManager.IFactory
{
  @NonNull
  public IAuditManager createAuditMgr ()
  {
    return new AuditManagerMongoDB ();
  }

  @NonNull
  public IUserManager createUserMgr ()
  {
    return new UserManagerMongoDB ();
  }

  @NonNull
  public IRoleManager createRoleMgr ()
  {
    return new RoleManagerMongoDB ();
  }

  @NonNull
  public IUserGroupManager createUserGroupMgr (@NonNull final IUserManager aUserMgr,
                                               @NonNull final IRoleManager aRoleMgr)
  {
    return new UserGroupManagerMongoDB (aUserMgr, aRoleMgr);
  }

  @NonNull
  public IUserTokenManager createUserTokenMgr (@NonNull final IUserManager aUserMgr)
  {
    return new UserTokenManagerMongoDB (aUserMgr);
  }

  @NonNull
  public IUserSettingsManager createUserSettingsMgr (@NonNull final IUserManager aUserMgr)
  {
    return new UserSettingsManagerMongoDB (aUserMgr);
  }

  /**
   * Install the MongoDB basic manager factory and instantiate the singleton. Must be called before
   * {@link PhotonSecurityManager#getInstance()} is called anywhere else.
   */
  public static void install ()
  {
    PhotonSecurityManager.setFactory (new PhotonSecurityManagerFactoryMongoDB ());
    PhotonSecurityManager.getInstance ();
  }
}
