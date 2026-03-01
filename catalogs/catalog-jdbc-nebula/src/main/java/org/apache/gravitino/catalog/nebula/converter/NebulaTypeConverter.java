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
package org.apache.gravitino.catalog.nebula.converter;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.commons.lang3.StringUtils;
import org.apache.gravitino.catalog.jdbc.converter.JdbcTypeConverter;
import org.apache.gravitino.rel.types.Type;
import org.apache.gravitino.rel.types.Types;

public class NebulaTypeConverter extends JdbcTypeConverter {

  private static final Pattern FIXED_STRING_PATTERN =
      Pattern.compile("fixed_string\\((\\d+)\\)", Pattern.CASE_INSENSITIVE);

  @Override
  public Type toGravitino(JdbcTypeBean typeBean) {
    String original = typeBean == null ? null : typeBean.getTypeName();
    if (StringUtils.isBlank(original)) {
      return Types.ExternalType.of("unknown");
    }

    String typeName = original.trim().toLowerCase(Locale.ROOT);
    Matcher fixedStringMatcher = FIXED_STRING_PATTERN.matcher(typeName);
    if (fixedStringMatcher.matches()) {
      return Types.VarCharType.of(Integer.parseInt(fixedStringMatcher.group(1)));
    }

    switch (typeName) {
      case "bool":
      case "boolean":
        return Types.BooleanType.get();
      case "int8":
        return Types.ByteType.get();
      case "int16":
        return Types.ShortType.get();
      case "int":
      case "int32":
        return Types.IntegerType.get();
      case "int64":
        return Types.LongType.get();
      case "float":
        return Types.FloatType.get();
      case "double":
        return Types.DoubleType.get();
      case "string":
        return Types.StringType.get();
      case "date":
        return Types.DateType.get();
      case "time":
        return Types.TimeType.get();
      case "datetime":
      case "timestamp":
        return Types.TimestampType.withoutTimeZone();
      default:
        return Types.ExternalType.of(original);
    }
  }

  @Override
  public String fromGravitino(Type type) {
    if (type instanceof Types.BooleanType) {
      return "bool";
    }
    if (type instanceof Types.ByteType) {
      return "int8";
    }
    if (type instanceof Types.ShortType) {
      return "int16";
    }
    if (type instanceof Types.IntegerType) {
      return "int32";
    }
    if (type instanceof Types.LongType) {
      return "int64";
    }
    if (type instanceof Types.FloatType) {
      return "float";
    }
    if (type instanceof Types.DoubleType) {
      return "double";
    }
    if (type instanceof Types.StringType) {
      return "string";
    }
    if (type instanceof Types.VarCharType) {
      return "fixed_string(" + ((Types.VarCharType) type).length() + ")";
    }
    if (type instanceof Types.FixedCharType) {
      return "fixed_string(" + ((Types.FixedCharType) type).length() + ")";
    }
    if (type instanceof Types.DateType) {
      return "date";
    }
    if (type instanceof Types.TimeType) {
      return "time";
    }
    if (type instanceof Types.TimestampType) {
      return "datetime";
    }
    if (type instanceof Types.ExternalType) {
      return ((Types.ExternalType) type).catalogString();
    }

    throw new IllegalArgumentException(
        String.format("Couldn't convert Gravitino type %s to Nebula type", type.simpleString()));
  }
}
