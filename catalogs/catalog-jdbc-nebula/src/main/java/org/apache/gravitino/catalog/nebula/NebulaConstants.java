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

public final class NebulaConstants {
  public static final String TAG_TABLE_PREFIX = "tag__";
  public static final String EDGE_TABLE_PREFIX = "edge__";

  public static final String NEBULA_OBJECT_TYPE_KEY = "nebula.object.type";
  public static final String NEBULA_OBJECT_NAME_KEY = "nebula.object.name";

  public static final String NEBULA_OBJECT_TYPE_TAG = "tag";
  public static final String NEBULA_OBJECT_TYPE_EDGE = "edge";

  public static final String SCHEMA_PROP_PARTITION_NUM = "partition_num";
  public static final String SCHEMA_PROP_REPLICA_FACTOR = "replica_factor";
  public static final String SCHEMA_PROP_VID_TYPE = "vid_type";

  public static final String NEBULA_GRAPHSPACE_KEY = "graphspace";
  public static final String NEBULA_GRAPHSPACE_BYPASS_KEY =
      "gravitino.bypass." + NEBULA_GRAPHSPACE_KEY;

  private NebulaConstants() {}
}
