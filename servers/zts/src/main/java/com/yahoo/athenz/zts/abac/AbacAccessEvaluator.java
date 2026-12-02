/*
 * Copyright The Athenz Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.yahoo.athenz.zts.abac;

import java.util.Map;

/** Evaluates a ZTS access request using trusted subject and resource attributes. */
public interface AbacAccessEvaluator {

    /**
     * @param input the ABAC input described in docs/zts_abac.md
     * @return true only when the policy explicitly allows the request
     */
    boolean evaluate(Map<String, Object> input);
}
