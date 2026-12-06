package com.murad.app.matrimony

import grails.gorm.transactions.Transactional
import grails.plugin.springsecurity.SpringSecurityService
import org.springframework.security.authentication.DisabledException
import org.springframework.security.authentication.LockedException

@Transactional
class SecurityService {

  static final String ADMIN_ROLE = 'ROLE_ADMIN'

  SpringSecurityService springSecurityService

  /**
   * Authenticate user with email and password
   */
  boolean authenticateUser(String email, String password) {
    if (!email || !password) {
      return false
    }
    try {
      // findWhere avoids the findByEMail property-name resolution quirk for "eMail"
      Person person = Person.findWhere(eMail: email)
      if (!person) {
        return false
      }

      if (!person.enabled) {
        throw new DisabledException("Account is disabled")
      }

      if (person.accountLocked) {
        throw new LockedException("Account is locked")
      }

      return springSecurityService.passwordEncoder.matches(password, person.password)
    } catch (Exception e) {
      log.error("Authentication failed for user: ${email}", e)
      return false
    }
  }

  /**
   * Change user password (the new password is encoded in Person.beforeUpdate)
   */
  boolean changePassword(Person person, String oldPassword, String newPassword) {
    if (!person || !oldPassword || !newPassword) {
      return false
    }
    if (!springSecurityService.passwordEncoder.matches(oldPassword, person.password)) {
      return false
    }

    person.password = newPassword
    return person.save(flush: true) != null
  }

  /**
   * Reset password with token
   */
  boolean resetPassword(String token, String newPassword) {
    if (!token || !newPassword) {
      return false
    }
    Person person = Person.findWhere(passwordResetToken: token)
    if (!person) {
      return false
    }

    person.password = newPassword
    person.passwordResetToken = null
    return person.save(flush: true) != null
  }

  /**
   * Generate password reset token
   */
  String generatePasswordResetToken(String email) {
    if (!email) {
      return null
    }
    Person person = Person.findWhere(eMail: email)
    if (!person) {
      return null
    }

    String token = UUID.randomUUID().toString()
    person.passwordResetToken = token
    return person.save(flush: true) ? token : null
  }

  /**
   * Enable/Disable user account
   */
  boolean toggleUserAccount(Long userId, boolean enabled) {
    Person person = Person.get(userId)
    if (!person) {
      return false
    }

    person.enabled = enabled
    return person.save(flush: true) != null
  }

  /**
   * Lock/Unlock user account
   */
  boolean toggleAccountLock(Long userId, boolean locked) {
    Person person = Person.get(userId)
    if (!person) {
      return false
    }

    person.accountLocked = locked
    return person.save(flush: true) != null
  }

  /**
   * Get user statistics
   */
  Map getUserStatistics() {
    // Count people who have the admin role via the Person.personTypes association
    int admins = Person.createCriteria().count {
      personTypes {
        eq('personTypeName', ADMIN_ROLE)
      }
    } as int

    return [
      totalUsers : Person.count(),
      activeUsers: Person.countByEnabled(true),
      lockedUsers: Person.countByAccountLocked(true),
      adminUsers : admins
    ]
  }
}
