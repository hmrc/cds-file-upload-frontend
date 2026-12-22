/*
 * Copyright 2026 HM Revenue & Customs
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

package controllers

import base.{IntegrationSpec, MessageSpec}
import models.UnauthorisedReason.{UserEoriNotAllowed, UserIsAgent}
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import org.scalatest.matchers.should.Matchers.*

class UnauthorisedControllerISpec extends IntegrationSpec with MessageSpec {

  "UnauthorisedController" when {

    "onAgentKickOut and reason is UserIsAgent" must {
      "return Ok and unauthorisedAgent view" in {
        val request = FakeRequest(GET, routes.UnauthorisedController.onAgentKickOut(UserIsAgent).url)
        val result = route(fakeApplication(), request).value
        status(result) mustEqual OK
        contentAsString(result) should include(messages("unauthorisedAgent.heading"))
      }
    }

    "onAgentKickOut and reason is UserEoriNotAllowed" must {
      "return Ok and unauthorisedAgent view" in {
        val request = FakeRequest(GET, routes.UnauthorisedController.onAgentKickOut(UserEoriNotAllowed).url)
        val result = route(fakeApplication(), request).value
        status(result) mustEqual OK
        contentAsString(result) should include(messages("unauthorisedAgent.heading"))
      }
    }
  }

}
