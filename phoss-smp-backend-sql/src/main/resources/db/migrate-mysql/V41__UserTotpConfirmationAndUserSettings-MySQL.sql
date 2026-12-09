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
ALTER TABLE `smp_sectotp` ADD COLUMN `confdt` datetime NULL COMMENT 'The date and time the enrollment was confirmed';

-- Generic per-user settings, written by the ph-oton UserSettingsManagerJDBC (8.9.0+)
-- One row per user and setting key. The primary key starts with 'userid', so it also serves the
-- lookup of all settings of one user. 'settingvalue' is nullable, because Oracle stores an empty
-- string as NULL - the manager never writes NULL but deletes the row instead.
CREATE TABLE `smp_secusersetting` (
  `userid`        varchar(45)  NOT NULL COMMENT 'The ID of the user this setting belongs to',
  `settingkey`    varchar(255) NOT NULL COMMENT 'The unified (trimmed, lower case) setting key',
  `settingvalue`  longtext              COMMENT 'The setting value',
  `lastmoddt`     datetime(3)           COMMENT 'The date and time of the last modification',
  `lastmoduserid` varchar(45)           COMMENT 'The ID of the user who last modified the setting',
  PRIMARY KEY (`userid`, `settingkey`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8 COMMENT='SMP generic per-user settings';
