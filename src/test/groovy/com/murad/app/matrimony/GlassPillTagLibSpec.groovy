package com.murad.app.matrimony

import grails.testing.web.taglib.TagLibUnitTest
import spock.lang.Specification

class GlassPillTagLibSpec extends Specification implements TagLibUnitTest<GlassPillTagLib> {

     void "test simple tag as method"() {
       expect:
       tagLib.simple()
     }
}
