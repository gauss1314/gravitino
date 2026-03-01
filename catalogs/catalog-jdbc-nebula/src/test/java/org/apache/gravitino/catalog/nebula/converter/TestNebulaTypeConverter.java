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

import org.apache.gravitino.catalog.jdbc.converter.JdbcTypeConverter;
import org.apache.gravitino.rel.types.Types;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class TestNebulaTypeConverter {

  private final NebulaTypeConverter converter = new NebulaTypeConverter();

  @Test
  public void testToGravitinoType() {
    Assertions.assertEquals(
        Types.BooleanType.get(), converter.toGravitino(new JdbcTypeConverter.JdbcTypeBean("bool")));
    Assertions.assertEquals(
        Types.IntegerType.get(),
        converter.toGravitino(new JdbcTypeConverter.JdbcTypeBean("int32")));
    Assertions.assertEquals(
        Types.LongType.get(), converter.toGravitino(new JdbcTypeConverter.JdbcTypeBean("int64")));
    Assertions.assertEquals(
        Types.StringType.get(),
        converter.toGravitino(new JdbcTypeConverter.JdbcTypeBean("string")));
    Assertions.assertEquals(
        Types.VarCharType.of(32),
        converter.toGravitino(new JdbcTypeConverter.JdbcTypeBean("fixed_string(32)")));
    Assertions.assertEquals(
        Types.ExternalType.of("vertex"),
        converter.toGravitino(new JdbcTypeConverter.JdbcTypeBean("vertex")));
  }

  @Test
  public void testFromGravitinoType() {
    Assertions.assertEquals("bool", converter.fromGravitino(Types.BooleanType.get()));
    Assertions.assertEquals("int64", converter.fromGravitino(Types.LongType.get()));
    Assertions.assertEquals("string", converter.fromGravitino(Types.StringType.get()));
    Assertions.assertEquals("fixed_string(16)", converter.fromGravitino(Types.VarCharType.of(16)));
    Assertions.assertEquals("vertex", converter.fromGravitino(Types.ExternalType.of("vertex")));
  }
}
