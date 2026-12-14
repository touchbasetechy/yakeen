package com.murad.app.matrimony.websocket

import grails.testing.web.interceptor.InterceptorUnitTest
import spock.lang.Specification

class ChatChannelInterceptorSpec extends Specification implements InterceptorUnitTest<ChatChannelInterceptor> {

    void "test interceptor matching"() {
        when:
        withRequest(controller: "chatchannel")

        then:
        interceptor.doesMatch()
    }
}
