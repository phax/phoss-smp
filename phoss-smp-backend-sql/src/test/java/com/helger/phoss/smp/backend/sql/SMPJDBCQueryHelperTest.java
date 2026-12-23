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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.CommonsHashSet;
import com.helger.collection.commons.ICommonsSet;
import com.helger.collection.paging.PagingSpec;
import com.helger.collection.paging.SortField;
import com.helger.db.api.EDatabaseSystemType;
import com.helger.db.api.paging.DBSearchCondition;
import com.helger.db.api.paging.DBTableColumnHelper;
import com.helger.db.api.paging.IDBColumnNameResolver;
import com.helger.phoss.smp.domain.redirect.ESMPRedirectColumn;
import com.helger.phoss.smp.domain.servicegroup.ESMPServiceGroupColumn;

/**
 * Test class for class {@link SMPJDBCQueryHelper}.
 *
 * @author Philip Helger
 */
public final class SMPJDBCQueryHelperTest
{
  @Test
  public void testExistsAnyRowPerDatabase ()
  {
    // MySQL has no FETCH FIRST at all, and SQL Server rejects OFFSET/FETCH without an ORDER BY,
    // so the standard syntax cannot be used for all of them
    assertEquals ("SELECT 1 FROM smp_sg LIMIT 1",
                  SMPJDBCQueryHelper.getExistsAnyRow (EDatabaseSystemType.MYSQL, "smp_sg"));
    assertEquals ("SELECT TOP 1 1 FROM smp_sg",
                  SMPJDBCQueryHelper.getExistsAnyRow (EDatabaseSystemType.SQLSERVER, "smp_sg"));
    assertEquals ("SELECT 1 FROM smp_sg FETCH FIRST 1 ROW ONLY",
                  SMPJDBCQueryHelper.getExistsAnyRow (EDatabaseSystemType.POSTGRESQL, "smp_sg"));
    assertEquals ("SELECT 1 FROM smp_sg FETCH FIRST 1 ROW ONLY",
                  SMPJDBCQueryHelper.getExistsAnyRow (EDatabaseSystemType.ORACLE, "smp_sg"));
    assertEquals ("SELECT 1 FROM smp_sg FETCH FIRST 1 ROW ONLY",
                  SMPJDBCQueryHelper.getExistsAnyRow (EDatabaseSystemType.DB2, "smp_sg"));
  }

  @Test
  public void testExistsAnyRowIsDefinedForEverySupportedDatabase ()
  {
    // Every database the SQL backend accepts must produce a statement - a new one must not
    // silently fall into a syntax that it does not support
    for (final EDatabaseSystemType e : new EDatabaseSystemType [] { EDatabaseSystemType.DB2,
                                                                    EDatabaseSystemType.MYSQL,
                                                                    EDatabaseSystemType.ORACLE,
                                                                    EDatabaseSystemType.POSTGRESQL,
                                                                    EDatabaseSystemType.SQLSERVER })
    {
      final String sSQL = SMPJDBCQueryHelper.getExistsAnyRow (e, "smp_sg");
      assertTrue (e.toString (), sSQL.startsWith ("SELECT "));
      assertTrue (e.toString (), sSQL.contains ("smp_sg"));
    }
  }

  @Test
  public void testColumnNameResolver ()
  {
    final IDBColumnNameResolver aResolver = DBTableColumnHelper.createColumnNameResolver (ESMPServiceGroupColumn.values ());

    // A logical column that consists of two SQL columns
    assertEquals (new CommonsArrayList <> ("sg.businessIdentifierScheme", "sg.businessIdentifier"),
                  aResolver.getAllSQLColumnNames ("participantid"));
    assertEquals (new CommonsArrayList <> ("so.username"), aResolver.getAllSQLColumnNames ("owner"));

    // A forged field name must never resolve
    assertNull (aResolver.getAllSQLColumnNames ("sg.businessIdentifier"));
    assertNull (aResolver.getAllSQLColumnNames ("1; DROP TABLE smp_service_group"));
    assertNull (aResolver.getAllSQLColumnNames ("unknown"));
  }

  @Test
  public void testColumnNameResolverSkipsNonSortable ()
  {
    // The Business Card name is searchable but not sortable, so it may not appear in ORDER BY
    final IDBColumnNameResolver aResolver;
    aResolver = DBTableColumnHelper.createColumnNameResolver (com.helger.phoss.smp.domain.businesscard.ESMPBusinessCardColumn.values ());
    assertEquals (new CommonsArrayList <> ("pid"), aResolver.getAllSQLColumnNames ("servicegroup"));
    assertNull (aResolver.getAllSQLColumnNames ("name"));
  }

  @Test
  public void testOrderByAlwaysPresent ()
  {
    // A paging specification without any sort field must still create an ORDER BY, because paging
    // without a deterministic order returns arbitrary rows. This is the case for the initial
    // request of a page, where the client did not (yet) request a specific order.
    assertEquals (" ORDER BY sg.businessIdentifierScheme ASC, sg.businessIdentifier ASC LIMIT 25 OFFSET 0",
                  DBTableColumnHelper.getOrderByAndPagingClause (EDatabaseSystemType.MYSQL,
                                                                ESMPServiceGroupColumn.values (),
                                                                new PagingSpec (0, 25)));

    // Same for a specification whose sort fields are all unknown or non-sortable
    assertEquals (" ORDER BY sg.businessIdentifierScheme ASC, sg.businessIdentifier ASC LIMIT 25 OFFSET 50",
                  DBTableColumnHelper.getOrderByAndPagingClause (EDatabaseSystemType.MYSQL,
                                                                ESMPServiceGroupColumn.values (),
                                                                new PagingSpec (50,
                                                                                25,
                                                                                SortField.ascending ("no-such-field"))));

    // An explicitly requested order wins over the default
    assertEquals (" ORDER BY so.username DESC OFFSET 0 ROWS FETCH NEXT 25 ROWS ONLY",
                  DBTableColumnHelper.getOrderByAndPagingClause (EDatabaseSystemType.POSTGRESQL,
                                                                ESMPServiceGroupColumn.values (),
                                                                new PagingSpec (0,
                                                                                25,
                                                                                SortField.descending ("owner"))));

    // Even without any paging an order is created
    assertEquals (" ORDER BY sg.businessIdentifierScheme ASC, sg.businessIdentifier ASC",
                  DBTableColumnHelper.getOrderByAndPagingClause (EDatabaseSystemType.MYSQL,
                                                                ESMPServiceGroupColumn.values (),
                                                                PagingSpec.UNLIMITED));
  }

  @Test
  public void testDefaultOrderIsTheDeclaredOne ()
  {
    // Not just "the first column": Redirects sort by service group AND document type, which is what
    // the enum declares
    assertEquals (" ORDER BY businessIdentifierScheme ASC, businessIdentifier ASC," +
                  " documentIdentifierScheme ASC, documentIdentifier ASC" +
                  " LIMIT 25 OFFSET 0",
                  DBTableColumnHelper.getOrderByAndPagingClause (EDatabaseSystemType.MYSQL,
                                                                ESMPRedirectColumn.values (),
                                                                new PagingSpec (0, 25)));

    // The Business Card name is searchable but not sortable, so it is not part of the default order
    assertEquals (" ORDER BY pid ASC LIMIT 25 OFFSET 0",
                  DBTableColumnHelper.getOrderByAndPagingClause (EDatabaseSystemType.MYSQL,
                                                                com.helger.phoss.smp.domain.businesscard.ESMPBusinessCardColumn.values (),
                                                                new PagingSpec (0, 25)));
  }

  @Test
  public void testLobSortExpression ()
  {
    // Oracle and DB2 cannot sort by a CLOB column
    assertEquals ("DBMS_LOB.SUBSTR(redirectionUrl, 1000, 1)",
                  DBTableColumnHelper.getLobSortExpression (EDatabaseSystemType.ORACLE, "redirectionUrl"));
    assertEquals ("CAST(redirectionUrl AS VARCHAR(1000))",
                  DBTableColumnHelper.getLobSortExpression (EDatabaseSystemType.DB2, "redirectionUrl"));
    assertEquals ("redirectionUrl",
                  DBTableColumnHelper.getLobSortExpression (EDatabaseSystemType.MYSQL, "redirectionUrl"));
    assertEquals ("redirectionUrl",
                  DBTableColumnHelper.getLobSortExpression (EDatabaseSystemType.POSTGRESQL, "redirectionUrl"));
    assertEquals ("redirectionUrl",
                  DBTableColumnHelper.getLobSortExpression (EDatabaseSystemType.SQLSERVER, "redirectionUrl"));
  }

  @Test
  public void testOrderByLobColumn ()
  {
    final ICommonsSet <String> aLobColumnNames = new CommonsHashSet <> ("redirectionUrl");

    // Only the LOB column is changed
    assertEquals (" ORDER BY DBMS_LOB.SUBSTR(redirectionUrl, 1000, 1) DESC OFFSET 0 ROWS FETCH NEXT 25 ROWS ONLY",
                  DBTableColumnHelper.getOrderByAndPagingClause (EDatabaseSystemType.ORACLE,
                                                                ESMPRedirectColumn.values (),
                                                                new PagingSpec (0,
                                                                                25,
                                                                                SortField.descending ("targeturl")),
                                                                aLobColumnNames));
    assertEquals (" ORDER BY documentIdentifierScheme ASC, documentIdentifier ASC OFFSET 0 ROWS FETCH NEXT 25 ROWS ONLY",
                  DBTableColumnHelper.getOrderByAndPagingClause (EDatabaseSystemType.ORACLE,
                                                                ESMPRedirectColumn.values (),
                                                                new PagingSpec (0,
                                                                                25,
                                                                                SortField.ascending ("doctypeid")),
                                                                aLobColumnNames));
    assertEquals (" ORDER BY redirectionUrl ASC LIMIT 25 OFFSET 0",
                  DBTableColumnHelper.getOrderByAndPagingClause (EDatabaseSystemType.MYSQL,
                                                                ESMPRedirectColumn.values (),
                                                                new PagingSpec (0,
                                                                                25,
                                                                                SortField.ascending ("targeturl")),
                                                                aLobColumnNames));
  }

  @Test
  public void testSearchConditionEmpty ()
  {
    assertTrue (DBTableColumnHelper.createSearchCondition (ESMPServiceGroupColumn.values (), null).isEmpty ());
    assertTrue (DBTableColumnHelper.createSearchCondition (ESMPServiceGroupColumn.values (), "").isEmpty ());
  }

  @Test
  public void testSearchConditionServiceGroup ()
  {
    // Only the participant ID is searchable, and it consists of two columns
    final DBSearchCondition aSC = DBTableColumnHelper.createSearchCondition (ESMPServiceGroupColumn.values (), "0088");
    assertFalse (aSC.isEmpty ());
    assertEquals ("(LOWER(sg.businessIdentifierScheme) LIKE ? ESCAPE '!'" +
                  " OR LOWER(sg.businessIdentifier) LIKE ? ESCAPE '!')",
                  aSC.getSQL ());
    assertEquals (new CommonsArrayList <> ("%0088%", "%0088%"), aSC.getAllParams ());
  }

  @Test
  public void testSearchConditionRedirect ()
  {
    final DBSearchCondition aSC = DBTableColumnHelper.createSearchCondition (ESMPRedirectColumn.values (), "x");
    // 2 + 2 + 1 columns
    assertEquals (5, aSC.getAllParams ().size ());
    assertTrue (aSC.getSQL ().contains ("LOWER(redirectionUrl) LIKE ?"));
  }

  @Test
  public void testSearchConditionBusinessCardNames ()
  {
    final DBSearchCondition aSC;
    aSC = DBTableColumnHelper.createSearchCondition (com.helger.phoss.smp.domain.businesscard.ESMPBusinessCardColumn.values (),
                                                    "Acme");

    // Service Group ID, the legacy single name and the multilingual names JSON
    assertEquals (3, aSC.getAllParams ().size ());
    assertTrue (aSC.getSQL ().contains ("LOWER(name) LIKE ?"));
    assertTrue (aSC.getSQL ().contains ("LOWER(names) LIKE ?"));
  }

  @Test
  public void testLikePatternEscaping ()
  {
    // The search text is lower cased and enclosed in wildcards
    assertEquals ("%abc%", DBTableColumnHelper.getLikePattern ("AbC"));

    // LIKE wildcards in the search text must be matched literally
    assertEquals ("%100!% of a!_b%", DBTableColumnHelper.getLikePattern ("100% of a_b"));

    // The escape character itself must be escaped
    assertEquals ("%a!!b%", DBTableColumnHelper.getLikePattern ("a!b"));

    // Empty search text
    assertEquals ("%%", DBTableColumnHelper.getLikePattern (""));
  }
}
