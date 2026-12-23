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
package com.helger.phoss.smp.backend.sql;

import java.util.Set;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.Nonempty;
import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.paging.IPagingSpec;
import com.helger.db.api.EDatabaseSystemType;
import com.helger.db.api.paging.DBTableColumnHelper;
import com.helger.phoss.smp.domain.ISMPTableColumn;

/**
 * Helper class to create the SQL clauses for the database type of the SMP. The database independent
 * parts for sorting, paging and searching are in {@link DBTableColumnHelper} of ph-db.
 *
 * @author Philip Helger
 * @since 8.2.1
 */
@Immutable
public final class SMPJDBCQueryHelper
{
  private SMPJDBCQueryHelper ()
  {}

  /**
   * Create the combined <code>ORDER BY</code> and paging clause for the provided paging
   * specification, for the database type of the SMP.
   *
   * @param aColumns
   *        All available columns. May not be <code>null</code>.
   * @param aPagingSpec
   *        The paging specification to be applied. May not be <code>null</code>.
   * @return The SQL clause, starting with a blank. Never <code>null</code> but maybe empty.
   * @see DBTableColumnHelper#getOrderByAndPagingClause(EDatabaseSystemType,
   *      com.helger.db.api.paging.IDBTableColumn[], IPagingSpec)
   */
  @NonNull
  public static String getOrderByAndPagingClause (@NonNull final ISMPTableColumn <?> [] aColumns,
                                                  @NonNull final IPagingSpec aPagingSpec)
  {
    return DBTableColumnHelper.getOrderByAndPagingClause (SMPDataSourceSingleton.getDatabaseType (),
                                                          aColumns,
                                                          aPagingSpec);
  }

  /**
   * Create the combined <code>ORDER BY</code> and paging clause for the provided paging
   * specification, for a table that contains LOB columns, for the database type of the SMP.
   *
   * @param aColumns
   *        All available columns. May not be <code>null</code>.
   * @param aPagingSpec
   *        The paging specification to be applied. May not be <code>null</code>.
   * @param aLobColumnNames
   *        The SQL names of all columns that are LOB columns in at least one database system. May
   *        be <code>null</code>.
   * @return The SQL clause, starting with a blank. Never <code>null</code> but maybe empty.
   * @since 8.8.0
   * @see DBTableColumnHelper#getOrderByAndPagingClause(EDatabaseSystemType,
   *      com.helger.db.api.paging.IDBTableColumn[], IPagingSpec, Set)
   */
  @NonNull
  public static String getOrderByAndPagingClause (@NonNull final ISMPTableColumn <?> [] aColumns,
                                                  @NonNull final IPagingSpec aPagingSpec,
                                                  @Nullable final Set <String> aLobColumnNames)
  {
    return DBTableColumnHelper.getOrderByAndPagingClause (SMPDataSourceSingleton.getDatabaseType (),
                                                          aColumns,
                                                          aPagingSpec,
                                                          aLobColumnNames);
  }

  /**
   * Create the database specific SQL statement that returns one row if the provided table contains
   * at least one row, and no row otherwise.
   *
   * @param sTableName
   *        The name of the table to be checked. May neither be <code>null</code> nor empty.
   * @return The SQL statement. Never <code>null</code>.
   * @since 8.6.0
   */
  @NonNull
  public static String getExistsAnyRow (@NonNull @Nonempty final String sTableName)
  {
    return getExistsAnyRow (SMPDataSourceSingleton.getDatabaseType (), sTableName);
  }

  /**
   * Create the database specific SQL statement that returns one row if the provided table contains
   * at least one row, and no row otherwise. A plain <code>COUNT(*)</code> would be portable but
   * scans the whole table, which is wasteful if all that is asked is whether the table is empty.
   * <br>
   * The SQL standard <code>FETCH FIRST n ROWS ONLY</code> cannot be used for all systems: MySQL
   * does not support that syntax at all and needs <code>LIMIT</code>, and SQL Server rejects
   * <code>OFFSET</code>/<code>FETCH</code> unless the query also has an <code>ORDER BY</code>, so
   * it needs <code>TOP</code>.
   *
   * @param eDBType
   *        The database system to create the statement for. May not be <code>null</code>.
   * @param sTableName
   *        The name of the table to be checked. May neither be <code>null</code> nor empty.
   * @return The SQL statement. Never <code>null</code>.
   * @since 8.6.0
   */
  @NonNull
  public static String getExistsAnyRow (@NonNull final EDatabaseSystemType eDBType,
                                        @NonNull @Nonempty final String sTableName)
  {
    ValueEnforcer.notNull (eDBType, "DBType");
    ValueEnforcer.notEmpty (sTableName, "TableName");

    return switch (eDBType)
    {
      case MYSQL -> "SELECT 1 FROM " + sTableName + " LIMIT 1";
      case SQLSERVER -> "SELECT TOP 1 1 FROM " + sTableName;
      // DB2, Oracle and PostgreSQL support the SQL standard
      default -> "SELECT 1 FROM " + sTableName + " FETCH FIRST 1 ROW ONLY";
    };
  }

  /**
   * Create the database specific SQL expression that concatenates the provided SQL expressions to a
   * single string.
   *
   * @param aExpressions
   *        The SQL expressions to be concatenated. May neither be <code>null</code> nor empty.
   * @return The SQL expression. Never <code>null</code>.
   * @since 8.5.0
   */
  @NonNull
  public static String getStringConcat (@NonNull @Nonempty final String... aExpressions)
  {
    return getStringConcat (SMPDataSourceSingleton.getDatabaseType (), aExpressions);
  }

  /**
   * Create the database specific SQL expression that concatenates the provided SQL expressions to a
   * single string. MySQL cannot use the <code>||</code> operator, because it is the logical OR by
   * default, and SQL Server does not support it at all.
   *
   * @param eDBType
   *        The database system to create the expression for. May not be <code>null</code>.
   * @param aExpressions
   *        The SQL expressions to be concatenated. May neither be <code>null</code> nor empty.
   * @return The SQL expression. Never <code>null</code>.
   * @since 8.5.0
   */
  @NonNull
  public static String getStringConcat (@NonNull final EDatabaseSystemType eDBType,
                                        @NonNull @Nonempty final String... aExpressions)
  {
    ValueEnforcer.notNull (eDBType, "DBType");
    ValueEnforcer.notEmptyNoNullValue (aExpressions, "Expressions");

    if (aExpressions.length == 1)
      return aExpressions[0];

    switch (eDBType)
    {
      case MYSQL:
      case SQLSERVER:
        return "CONCAT(" + String.join (", ", aExpressions) + ")";
      default:
        return "(" + String.join (" || ", aExpressions) + ")";
    }
  }
}
