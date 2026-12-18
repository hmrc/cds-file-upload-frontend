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

package filters

import base.BaseSpec
import org.scalatest.concurrent.IntegrationPatience
import org.scalatestplus.play.guice.GuiceOneServerPerSuite
import play.api.Application
import play.api.inject.guice.GuiceApplicationBuilder
import play.api.libs.ws.{WSClient, WSResponse}
import play.api.libs.ws.writeableOf_urlEncodedSimpleForm
import play.api.mvc.Cookie
import play.api.mvc.Results.{NotFound, Ok}
import play.api.test.Helpers._
import play.filters.csrf.CSRF

class CsrfProtectionISpec extends BaseSpec with GuiceOneServerPerSuite with IntegrationPatience {

  private val actions = stubControllerComponents().actionBuilder
  private val csrfCookieName = "cds-file-upload-csrf"

  override def fakeApplication(): Application =
    new GuiceApplicationBuilder()
      .disable(Class.forName("Module"), classOf[uk.gov.hmrc.mongo.play.PlayMongoModule])
      .configure("play.http.router" -> null, "play.http.errorHandler" -> "play.api.http.DefaultHttpErrorHandler", "metrics.enabled" -> false)
      .routes {
        case (GET, "/csrf-test/start") => actions(Ok("Start"))
        case (GET, "/csrf-test/form") =>
          actions { request =>
            Ok(CSRF.getToken(request).value.value)
          }
        case (GET, "/csrf-test/favicon.ico") => actions(NotFound("Missing favicon"))
        case (POST, "/csrf-test/form")       => actions(Ok("Submitted"))
      }
      .build()

  private def cookie(response: WSResponse, name: String): Option[Cookie] =
    response.cookie(name).map(value => Cookie(value.name, value.value, httpOnly = value.httpOnly))

  private def browserRequest(path: String, browserCookies: Cookie*) =
    app.injector
      .instanceOf[WSClient]
      .url(s"http://localhost:$port$path")
      .withHttpHeaders(ACCEPT -> "text/html", COOKIE -> browserCookies.map(value => s"${value.name}=${value.value}").mkString("; "))

  private def startSession(): Cookie = {
    val result = browserRequest("/csrf-test/start").get().futureValue
    result.status mustBe OK
    cookie(result, "mdtp").value
  }

  "CSRF protection" should {
    "accept a valid form after a stale resource response replaces the session cookie" in {
      val initialSession = startSession()
      val form = browserRequest("/csrf-test/form", initialSession).get().futureValue
      val formCookies = Seq("mdtp", csrfCookieName).flatMap(cookie(form, _)).map(value => value.name -> value).toMap

      val staleResource = browserRequest("/csrf-test/favicon.ico", initialSession).get().futureValue
      staleResource.status mustBe NOT_FOUND
      val staleSession = cookie(staleResource, "mdtp").value
      val browserCookies = formCookies.updated("mdtp", staleSession).values.toSeq
      val submitted = browserRequest("/csrf-test/form", browserCookies: _*).post(Map("csrfToken" -> form.body)).futureValue

      submitted.status mustBe OK
      cookie(form, csrfCookieName).value.httpOnly mustBe true
    }

    "reject a form without a submitted token" in {
      val initialSession = startSession()
      val form = browserRequest("/csrf-test/form", initialSession).get().futureValue
      val csrfCookie = cookie(form, csrfCookieName).value
      val submitted = browserRequest("/csrf-test/form", initialSession, csrfCookie).post(Map("value" -> "test")).futureValue

      submitted.status mustBe FORBIDDEN
    }

    "reject a form without the CSRF cookie even when its body contains a token" in {
      val initialSession = startSession()
      val form = browserRequest("/csrf-test/form", initialSession).get().futureValue
      val submitted = browserRequest("/csrf-test/form", initialSession).post(Map("csrfToken" -> form.body)).futureValue

      submitted.status mustBe FORBIDDEN
    }
  }
}
