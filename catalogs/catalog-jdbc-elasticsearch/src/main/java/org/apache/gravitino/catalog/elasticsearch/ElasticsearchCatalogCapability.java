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

import org.apache.gravitino.connector.capability.Capability;
import org.apache.gravitino.connector.capability.CapabilityResult;

public class ElasticsearchCatalogCapability implements Capability {

  public static final String ELASTICSEARCH_SCHEMA_NAME = "default";
  public static final String ELASTICSEARCH_TABLE_NAME_PATTERN = "^[a-z0-9][a-z0-9._-]{0,254}$";

  @Override
  public CapabilityResult specificationOnName(Scope scope, String name) {
    if (scope == Scope.SCHEMA && !ELASTICSEARCH_SCHEMA_NAME.equals(name)) {
      return CapabilityResult.unsupported(
          String.format("The %s name '%s' is unsupported.", scope, name));
    }

    if (scope == Scope.TABLE && !name.matches(ELASTICSEARCH_TABLE_NAME_PATTERN)) {
      return CapabilityResult.unsupported(
          String.format("The %s name '%s' is illegal.", scope, name));
    }
    return CapabilityResult.SUPPORTED;
  }
}
