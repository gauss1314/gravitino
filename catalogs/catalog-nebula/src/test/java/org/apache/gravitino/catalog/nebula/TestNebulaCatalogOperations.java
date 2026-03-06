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

import java.util.List;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class TestNebulaCatalogOperations {

  @Test
  public void testParseHostPorts() {
    List<NebulaCatalogOperations.HostPort> hosts =
        NebulaCatalogOperations.parseHostPorts("127.0.0.1:9669,127.0.0.2:9670");
    Assertions.assertEquals(2, hosts.size());
    Assertions.assertEquals("127.0.0.1", hosts.get(0).host);
    Assertions.assertEquals(9669, hosts.get(0).port);
    Assertions.assertEquals("127.0.0.2", hosts.get(1).host);
    Assertions.assertEquals(9670, hosts.get(1).port);
  }

  @Test
  public void testNormalizeIdentifier() {
    Assertions.assertEquals("space1", NebulaCatalogOperations.normalizeIdentifier("`space1`"));
    Assertions.assertEquals("space2", NebulaCatalogOperations.normalizeIdentifier("\"space2\""));
    Assertions.assertEquals("space3", NebulaCatalogOperations.normalizeIdentifier("'space3'"));
    Assertions.assertEquals("space4", NebulaCatalogOperations.normalizeIdentifier("space4"));
  }

  @Test
  public void testParseHostPortsFailFast() {
    Assertions.assertThrows(
        IllegalArgumentException.class, () -> NebulaCatalogOperations.parseHostPorts("127.0.0.1"));
  }
}
