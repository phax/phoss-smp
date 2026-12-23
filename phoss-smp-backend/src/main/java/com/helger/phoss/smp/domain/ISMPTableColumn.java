/*
 * Copyright (C) 2015-2026 Philip Helger and contributors
 * philip[at]helger[dot]com
 *
 * The Original Code is Copyright The Peppol project (http://www.peppol.eu)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.helger.phoss.smp.domain;

import org.jspecify.annotations.Nullable;

import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.collection.commons.ICommonsList;
import com.helger.db.api.paging.IDBTableColumn;

/**
 * Adds the mapping onto the MongoDB fields to an {@link IDBTableColumn}, which already maps onto the
 * SQL columns. It is the single source of truth that ties the column shown in the UI to the SQL
 * column, to the MongoDB field and to an in-memory comparator, so that these four cannot drift
 * apart. It is implemented as an enum per domain object.
 *
 * @author Philip Helger
 * @param <DATATYPE>
 *        The domain object type this column belongs to
 * @since 8.2.1
 */
public interface ISMPTableColumn <DATATYPE> extends IDBTableColumn <DATATYPE>
{
  /**
   * @return The MongoDB field names this column maps to, in the order of precedence. May be
   *         <code>null</code> or empty if this column has no representation in the MongoDB backend.
   */
  @Nullable
  @ReturnsMutableCopy
  ICommonsList <String> getAllMongoFieldNames ();
}
