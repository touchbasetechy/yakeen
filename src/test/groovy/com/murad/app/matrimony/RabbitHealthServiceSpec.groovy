package com.murad.app.matrimony

import grails.testing.services.ServiceUnitTest
import spock.lang.Specification

class RabbitHealthServiceSpec extends Specification implements ServiceUnitTest<RabbitHealthService> {

     void "test something"() {
        expect:
        service.doSomething()
     }
}
