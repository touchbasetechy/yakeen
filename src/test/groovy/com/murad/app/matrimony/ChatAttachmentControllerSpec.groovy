package com.murad.app.matrimony

import grails.testing.web.controllers.ControllerUnitTest
import spock.lang.Specification

class ChatAttachmentControllerSpec extends Specification implements ControllerUnitTest<ChatAttachmentController> {

     void "test index action"() {
        when:
        controller.index()

        then:
        status == 200

     }
}
