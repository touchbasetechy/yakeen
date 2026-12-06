package com.murad.app.matrimony.pill

import grails.testing.web.taglib.TagLibUnitTest
import spock.lang.Specification

class GlassNoDataPillTagLibSpec extends Specification implements TagLibUnitTest<GlassNoDataPillTagLib> {

     void "test simple tag as method"() {
       expect:
       tagLib.simple()
     }
}
