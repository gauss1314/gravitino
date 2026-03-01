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

import static org.apache.gravitino.rel.Column.DEFAULT_VALUE_NOT_SET;
import static org.apache.gravitino.rel.Column.DEFAULT_VALUE_OF_CURRENT_TIMESTAMP;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import org.apache.commons.lang3.StringUtils;
import org.apache.gravitino.catalog.jdbc.converter.JdbcColumnDefaultValueConverter;
import org.apache.gravitino.catalog.jdbc.converter.JdbcTypeConverter;
import org.apache.gravitino.rel.expressions.Expression;
import org.apache.gravitino.rel.expressions.UnparsedExpression;
import org.apache.gravitino.rel.expressions.literals.Literals;

public class NebulaColumnDefaultValueConverter extends JdbcColumnDefaultValueConverter {

  @Override
  public Expression toGravitino(
      JdbcTypeConverter.JdbcTypeBean columnType,
      String columnDefaultValue,
      boolean isExpression,
      boolean nullable) {
    if (StringUtils.isBlank(columnDefaultValue)) {
      return nullable ? Literals.NULL : DEFAULT_VALUE_NOT_SET;
    }

    String defaultValue = columnDefaultValue.trim();
    if (NULL.equalsIgnoreCase(defaultValue)) {
      return Literals.NULL;
    }
    if (CURRENT_TIMESTAMP.equalsIgnoreCase(defaultValue)) {
      return DEFAULT_VALUE_OF_CURRENT_TIMESTAMP;
    }

    if (isExpression || defaultValue.endsWith("()")) {
      return UnparsedExpression.of(defaultValue);
    }

    String typeName = columnType.getTypeName().toLowerCase();
    String unwrapped = unwrap(defaultValue);
    try {
      switch (typeName) {
        case "bool":
        case "boolean":
          return Literals.booleanLiteral(Boolean.parseBoolean(unwrapped));
        case "int8":
          return Literals.byteLiteral(Byte.parseByte(unwrapped));
        case "int16":
          return Literals.shortLiteral(Short.parseShort(unwrapped));
        case "int":
        case "int32":
          return Literals.integerLiteral(Integer.parseInt(unwrapped));
        case "int64":
          return Literals.longLiteral(Long.parseLong(unwrapped));
        case "float":
          return Literals.floatLiteral(Float.parseFloat(unwrapped));
        case "double":
          return Literals.doubleLiteral(Double.parseDouble(unwrapped));
        case "date":
          return Literals.dateLiteral(LocalDate.parse(unwrapped));
        case "time":
          return Literals.timeLiteral(LocalTime.parse(unwrapped));
        case "datetime":
        case "timestamp":
          return Literals.timestampLiteral(LocalDateTime.parse(unwrapped.replace(" ", "T")));
        case "string":
          return Literals.stringLiteral(unwrapped);
        default:
          return UnparsedExpression.of(defaultValue);
      }
    } catch (Exception e) {
      return UnparsedExpression.of(defaultValue);
    }
  }

  private static String unwrap(String value) {
    if (value.length() >= 2
        && ((value.startsWith("\"") && value.endsWith("\""))
            || (value.startsWith("'") && value.endsWith("'")))) {
      return value.substring(1, value.length() - 1);
    }
    return value;
  }
}
