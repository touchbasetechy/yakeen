package com.murad.app.matrimony

import grails.testing.web.controllers.ControllerUnitTest
import spock.lang.Specification

class ConnectivityControllerSpec extends Specification implements ControllerUnitTest<ConnectivityController> {

     void "test index action"() {
        when:
        controller.index()

        then:
        status == 200

     }
}
