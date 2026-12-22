package com.murad.app.matrimony

import grails.testing.gorm.DomainUnitTest
import spock.lang.Specification

class ChatAttachmentSpec extends Specification implements DomainUnitTest<ChatAttachment> {

     void "test domain constraints"() {
        when:
        ChatAttachment domain = new ChatAttachment()
        //TODO: Set domain props here

        then:
        domain.validate()
     }
}
