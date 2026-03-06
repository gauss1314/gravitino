/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *  http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.apache.gravitino.catalog.nebula;

import java.util.Locale;
import org.apache.gravitino.rel.types.Type;
import org.apache.gravitino.rel.types.Types;

public class NebulaTypeConverter {

  public Type fromNebulaType(String nebulaType) {
    if (nebulaType == null) {
      return Types.ExternalType.of("unknown");
    }

    String normalized = nebulaType.trim().toLowerCase(Locale.ROOT);
    if (normalized.startsWith("fixed_string") || normalized.startsWith("string")) {
      return Types.StringType.get();
    }
    if (normalized.equals("bool") || normalized.equals("boolean")) {
      return Types.BooleanType.get();
    }
    if (normalized.equals("int8")) {
      return Types.ByteType.get();
    }
    if (normalized.equals("int16")) {
      return Types.ShortType.get();
    }
    if (normalized.equals("int32") || normalized.equals("int")) {
      return Types.IntegerType.get();
    }
    if (normalized.equals("int64")) {
      return Types.LongType.get();
    }
    if (normalized.equals("float")) {
      return Types.FloatType.get();
    }
    if (normalized.equals("double")) {
      return Types.DoubleType.get();
    }
    if (normalized.equals("date")) {
      return Types.DateType.get();
    }
    if (normalized.equals("time")) {
      return Types.TimeType.get();
    }
    if (normalized.equals("datetime") || normalized.equals("timestamp")) {
      return Types.TimestampType.withoutTimeZone();
    }
    return Types.ExternalType.of(nebulaType);
  }
}
