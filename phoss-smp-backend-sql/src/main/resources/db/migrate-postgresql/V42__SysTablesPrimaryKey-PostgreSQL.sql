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

-- Add a surrogate primary key to 'smp_sys_migration' and 'smp_sys_message' (8.9.0+)
-- Every table needs a primary key, also tables that are only appended to: MySQL InnoDB Cluster /
-- Group Replication rejects the first INSERT into a table without one, and replication tools need
-- it to address a row. 'smp_sys_migration' may contain the same migration ID several times (one row
-- per attempt) and 'smp_sys_message' holds at most one row, so neither has a natural key.
-- Existing rows are numbered automatically. The ph-oton SystemMigrationManagerJDBC and
-- SystemMessageManagerJDBC neither insert nor read the column.
-- An installation that already has its own primary key on one of these tables must remove it before
-- this migration runs, otherwise the migration fails. On MySQL this is e.g. the invisible column
-- 'my_row_id', created if the setting 'sql_generate_invisible_primary_key' was enabled when the
-- table was created ("ERROR 1075: Incorrect table definition; there can be only one auto column"),
-- or a key column added by an administrator ("ERROR 1068: Multiple primary key defined").
ALTER TABLE smp_sys_migration ADD COLUMN id serial;
ALTER TABLE smp_sys_migration ADD PRIMARY KEY (id);
ALTER TABLE smp_sys_message ADD COLUMN id serial;
ALTER TABLE smp_sys_message ADD PRIMARY KEY (id);
