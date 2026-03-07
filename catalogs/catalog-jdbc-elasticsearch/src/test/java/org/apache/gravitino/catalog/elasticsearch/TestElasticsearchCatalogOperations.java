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

import java.util.List;
import org.apache.http.HttpHost;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class TestElasticsearchCatalogOperations {

  @Test
  public void testParseHosts() {
    List<HttpHost> hosts =
        ElasticsearchCatalogOperations.parseHosts(
            "http://127.0.0.1:9200,https://es.example.com:9243,localhost:9201");
    Assertions.assertEquals(3, hosts.size());
    Assertions.assertEquals("http", hosts.get(0).getSchemeName());
    Assertions.assertEquals("127.0.0.1", hosts.get(0).getHostName());
    Assertions.assertEquals(9200, hosts.get(0).getPort());
    Assertions.assertEquals("https", hosts.get(1).getSchemeName());
    Assertions.assertEquals("es.example.com", hosts.get(1).getHostName());
    Assertions.assertEquals(9243, hosts.get(1).getPort());
    Assertions.assertEquals("http", hosts.get(2).getSchemeName());
    Assertions.assertEquals("localhost", hosts.get(2).getHostName());
    Assertions.assertEquals(9201, hosts.get(2).getPort());
  }

  @Test
  public void testParseHostsWithInvalidAddress() {
    Assertions.assertThrows(
        IllegalArgumentException.class, () -> ElasticsearchCatalogOperations.parseHosts("foo"));
  }
}
