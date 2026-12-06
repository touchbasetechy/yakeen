package com.murad.app.matrimony

import grails.gorm.transactions.Transactional
import grails.plugin.springsecurity.SpringSecurityService
import org.springframework.security.core.userdetails.UserDetails
import org.springframework.security.core.userdetails.UserDetailsService
import org.springframework.security.core.userdetails.UsernameNotFoundException

@Transactional
class UserService implements UserDetailsService {

  static final String DEFAULT_ROLE = 'ROLE_USER'

  SpringSecurityService springSecurityService

  @Override
  UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
    // findWhere avoids the findByEMail property-name resolution quirk for "eMail"
    Person person = Person.findWhere(eMail: username)
    if (!person) {
      throw new UsernameNotFoundException("User not found: ${username}")
    }
    // Spring Security reads authorities after this session closes, so initialise the lazy collection now
    person.personTypes?.size()
    return person
  }

  Person createUser(String firstName, String lastName, String email, String password, String mobileNumber = null) {
    Person person = new Person(
      firstName: firstName,
      lastName: lastName,
      eMail: email,
      password: password,        // encoded in Person.beforeInsert
      mobileNumber: mobileNumber,
      enabled: true
    )

    // Attach the default role before the first save so everything persists in one go
    person.addToPersonTypes(findOrCreateRole(DEFAULT_ROLE))

    if (person.save(flush: true)) {
      return person
    }
    log.error("Could not create user ${email}: ${person.errors}")
    return null
  }

  boolean addRoleToUser(Person person, String roleName) {
    PersonType role = findOrCreateRole(roleName)
    if (person.personTypes?.contains(role)) {
      return false
    }
    person.addToPersonTypes(role)
    person.save(flush: true, failOnError: true)
    return true
  }

  boolean removeRoleFromUser(Person person, String roleName) {
    PersonType role = PersonType.findByPersonTypeName(roleName)
    if (role && person.personTypes?.contains(role)) {
      person.removeFromPersonTypes(role)
      person.save(flush: true, failOnError: true)
      return true
    }
    return false
  }

  List<String> getUserRoles(Person person) {
    return person.personTypes.collect { it.personTypeName } as List<String>
  }

  /**
   * Find or create a user for an OAuth2 login.
   * ASSUMPTIONS (adjust if your OAuthID differs): OAuthID has String provider, String uid
   * and a Person property named "person".
   */
  UserDetails loadUserByOAuth2(String provider, String uid, Map attributes) {
    OAuthID oauthId = OAuthID.findWhere(provider: provider, uid: uid)
    Person user = oauthId?.person

    if (!user) {
      String email = (attributes?.email ?: "${provider}-${uid}@oauth.local") as String
      user = Person.findWhere(eMail: email)   // link to an existing account with the same email

      if (!user) {
        String fullName = (attributes?.name ?: '') as String
        String first = (attributes?.given_name ?: fullName.tokenize(' ')?.getAt(0) ?: provider) as String
        String last = (attributes?.family_name ?: (fullName.tokenize(' ').size() > 1 ? fullName.tokenize(' ').drop(1).join(' ') : null) ?: 'User') as String

        user = new Person(
          firstName: first,
          lastName: last,
          eMail: email,
          password: UUID.randomUUID().toString(),   // random password for OAuth-only users
          enabled: true
        )
        user.addToPersonTypes(findOrCreateRole(DEFAULT_ROLE))

        if (!user.save(flush: true)) {
          log.error("Couldn't save user: ${user.errors}")
          return null
        }
      }

      oauthId = new OAuthID(provider: provider, uid: uid, person: user)
      if (!oauthId.save(flush: true)) {
        log.error("Couldn't save OAuthID: ${oauthId.errors}")
        return null
      }
    }

    // Make sure the user has at least the default role
    if (!user.personTypes) {
      user.addToPersonTypes(findOrCreateRole(DEFAULT_ROLE))
      user.save(flush: true, failOnError: true)
    }

    return loadUserByUsername(user.eMail)
  }

  private PersonType findOrCreateRole(String roleName) {
    PersonType.findByPersonTypeName(roleName) ?:
      new PersonType(personTypeName: roleName).save(flush: true, failOnError: true)
  }
}
