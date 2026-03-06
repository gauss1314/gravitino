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

import org.apache.gravitino.rel.types.Type;
import org.apache.gravitino.rel.types.Types;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class TestNebulaTypeConverter {

  @Test
  public void testKnownTypes() {
    NebulaTypeConverter converter = new NebulaTypeConverter();
    Assertions.assertEquals(Types.StringType.get(), converter.fromNebulaType("string"));
    Assertions.assertEquals(Types.StringType.get(), converter.fromNebulaType("fixed_string(32)"));
    Assertions.assertEquals(Types.BooleanType.get(), converter.fromNebulaType("bool"));
    Assertions.assertEquals(Types.ByteType.get(), converter.fromNebulaType("int8"));
    Assertions.assertEquals(Types.ShortType.get(), converter.fromNebulaType("int16"));
    Assertions.assertEquals(Types.IntegerType.get(), converter.fromNebulaType("int32"));
    Assertions.assertEquals(Types.LongType.get(), converter.fromNebulaType("int64"));
    Assertions.assertEquals(Types.FloatType.get(), converter.fromNebulaType("float"));
    Assertions.assertEquals(Types.DoubleType.get(), converter.fromNebulaType("double"));
    Assertions.assertEquals(Types.DateType.get(), converter.fromNebulaType("date"));
    Assertions.assertEquals(Types.TimeType.get(), converter.fromNebulaType("time"));
    Assertions.assertEquals(
        Types.TimestampType.withoutTimeZone(), converter.fromNebulaType("datetime"));
  }

  @Test
  public void testUnknownTypeFallsBackToExternal() {
    NebulaTypeConverter converter = new NebulaTypeConverter();
    Type type = converter.fromNebulaType("geography");
    Assertions.assertTrue(type instanceof Types.ExternalType);
    Assertions.assertEquals("geography", ((Types.ExternalType) type).catalogString());
  }
}
