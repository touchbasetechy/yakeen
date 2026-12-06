package com.murad.app.matrimony.table

import grails.testing.web.taglib.TagLibUnitTest
import spock.lang.Specification

class SimpleTableTagLibSpec extends Specification implements TagLibUnitTest<SimpleTableTagLib> {

     void "test simple tag as method"() {
       expect:
       tagLib.simple()
     }
}
