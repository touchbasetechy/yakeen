package com.murad.app.matrimony.websocket

import grails.testing.web.interceptor.InterceptorUnitTest
import spock.lang.Specification

class SessionAuthHandshakeInterceptorSpec extends Specification implements InterceptorUnitTest<SessionAuthHandshakeInterceptor> {

    void "test interceptor matching"() {
        when:
        withRequest(controller: "sessionauthhandshake")

        then:
        interceptor.doesMatch()
    }
}
