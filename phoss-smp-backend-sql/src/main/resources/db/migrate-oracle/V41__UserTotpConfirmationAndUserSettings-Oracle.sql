--
-- Copyright (C) 2019-2026 Philip Helger and contributors
-- philip[at]helger[dot]com
--
-- Licensed under the Apache License, Version 2.0 (the "License");
-- you may not use this file except in compliance with the License.
-- You may obtain a copy of the License at
--
--         http://www.apache.org/licenses/LICENSE-2.0
--
-- Unless required by applicable law or agreed to in writing, software
-- distributed under the License is distributed on an "AS IS" BASIS,
-- WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
-- See the License for the specific language governing permissions and
-- limitations under the License.
--

-- The date and time the TOTP enrollment was confirmed by the user (8.9.0+)
ALTER TABLE smp_sectotp ADD confdt timestamp NULL;

COMMENT ON COLUMN smp_sectotp.confdt IS 'The date and time the enrollment was confirmed';

-- Generic per-user settings, written by the ph-oton UserSettingsManagerJDBC (8.9.0+)
-- One row per user and setting key. The primary key starts with 'userid', so it also serves the
-- lookup of all settings of one user. 'settingvalue' is nullable, because Oracle stores an empty
-- string as NULL - the manager never writes NULL but deletes the row instead.
CREATE TABLE smp_secusersetting (
  userid        varchar(45)  NOT NULL,
  settingkey    varchar(255) NOT NULL,
  settingvalue  clob,
  lastmoddt     timestamp,
  lastmoduserid varchar(45),
  CONSTRAINT smp_secusersetting_pk PRIMARY KEY (userid, settingkey) USING INDEX tablespace USERS
);

COMMENT ON TABLE  smp_secusersetting               IS 'SMP generic per-user settings';
COMMENT ON COLUMN smp_secusersetting.userid        IS 'The ID of the user this setting belongs to';
COMMENT ON COLUMN smp_secusersetting.settingkey    IS 'The unified (trimmed, lower case) setting key';
COMMENT ON COLUMN smp_secusersetting.settingvalue  IS 'The setting value';
COMMENT ON COLUMN smp_secusersetting.lastmoddt     IS 'The date and time of the last modification';
COMMENT ON COLUMN smp_secusersetting.lastmoduserid IS 'The ID of the user who last modified the setting';
