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
package org.apache.gravitino.catalog.elasticsearch;

import co.elastic.clients.elasticsearch._types.mapping.Property;
import java.util.Locale;
import org.apache.gravitino.rel.types.Type;
import org.apache.gravitino.rel.types.Types;

public class ElasticsearchTypeConverter {

  public Type fromProperty(Property property) {
    if (property == null || property._kind() == null) {
      return Types.ExternalType.of("unknown");
    }
    switch (property._kind()) {
      case Boolean:
        return Types.BooleanType.get();
      case Byte:
        return Types.ByteType.get();
      case Short:
        return Types.ShortType.get();
      case Integer:
        return Types.IntegerType.get();
      case Long:
      case UnsignedLong:
        return Types.LongType.get();
      case Float:
      case HalfFloat:
      case ScaledFloat:
        return Types.FloatType.get();
      case Double:
        return Types.DoubleType.get();
      case Date:
      case DateNanos:
        return Types.TimestampType.withoutTimeZone();
      case Binary:
        return Types.BinaryType.get();
      case Text:
      case Keyword:
      case ConstantKeyword:
      case Wildcard:
      case Version:
      case Ip:
        return Types.StringType.get();
      default:
        return Types.ExternalType.of("elasticsearch:" + property._kind().jsonValue());
    }
  }

  public Type fromMappingType(String mappingType) {
    if (mappingType == null) {
      return Types.ExternalType.of("unknown");
    }
    String normalized = mappingType.trim().toLowerCase(Locale.ROOT);
    switch (normalized) {
      case "boolean":
        return Types.BooleanType.get();
      case "byte":
        return Types.ByteType.get();
      case "short":
        return Types.ShortType.get();
      case "integer":
        return Types.IntegerType.get();
      case "long":
      case "unsigned_long":
        return Types.LongType.get();
      case "float":
      case "half_float":
      case "scaled_float":
        return Types.FloatType.get();
      case "double":
        return Types.DoubleType.get();
      case "date":
      case "date_nanos":
        return Types.TimestampType.withoutTimeZone();
      case "binary":
        return Types.BinaryType.get();
      case "text":
      case "keyword":
      case "constant_keyword":
      case "wildcard":
      case "version":
      case "ip":
        return Types.StringType.get();
      default:
        return Types.ExternalType.of("elasticsearch:" + mappingType);
    }
  }
}
