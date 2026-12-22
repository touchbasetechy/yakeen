package com.murad.app.matrimony

import com.sun.net.httpserver.HttpServer
import grails.boot.GrailsApp
import grails.boot.config.GrailsAutoConfiguration
import grails.core.GrailsApplication
import groovy.util.logging.Slf4j
import org.springframework.context.ConfigurableApplicationContext

import java.sql.DriverManager
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit

@Slf4j
class Application extends GrailsAutoConfiguration {

  static final int FALLBACK_PORT = 8081
  static final int GRAILS_PORT = 8082

  static HttpServer fallbackServer
  static ScheduledExecutorService retryExecutor
  static GrailsApplication grailsApplication
  static ConfigurableApplicationContext ctx

  static void main(String[] args) {
    waitForInternet()
    //TODO: Remove the // comment from next line(//    waitForRabbit() ) in production environment.
//    waitForRabbit()         // blocks until RabbitMQ port is reachable (or gives up)

    if (isDbReachable()) {
      System.setProperty('server.port', GRAILS_PORT as String)
      ctx = GrailsApp.run(Application, args)
      logRabbitStatus()
      switchNginxUpstream('grails')
    } else {
      println "DB unreachable at startup — serving static fallback page."
      startFallbackServer()
      switchNginxUpstream('fallback')
      scheduleRetries(args)
    }

    waitForNginx()          // blocks until nginx is reachable (or gives up)
  }

  /** Internet is considered up if ANY probe endpoint accepts a TCP connection. */
  private static boolean isInternetReachable(int timeoutMs = 2000) {
    // host:port pairs; IPs are used so this works even when DNS is down
    List<List> probes = [
      ['1.1.1.1', 53],      // Cloudflare DNS
      ['8.8.8.8', 53],      // Google DNS
      ['9.9.9.9', 53],      // Quad9 DNS
      ['1.1.1.1', 443]      // Cloudflare HTTPS
    ]
    for (List p : probes) {
      Socket s = new Socket()
      try {
        s.connect(new InetSocketAddress((String) p[0], (int) p[1]), timeoutMs)
        return true
      } catch (IOException ignored) {
        // try next probe
      } finally {
        try {
          s.close()
        } catch (IOException ignored) {
        }
      }
    }
    return false
  }

  /**
   * Polls until internet is reachable, then returns so startup continues.
   * app.internet.check.enabled:         true/false (default true)
   * app.internet.check.intervalSeconds: delay between attempts (default 5)
   * app.internet.check.timeoutSeconds:  0 = wait forever (default), >0 = give up and exit(1)
   */
  private static void waitForInternet() {
    boolean enabled = setting('app.internet.check.enabled', 'APP_INTERNET_CHECK_ENABLED', 'true').toBoolean()
    if (!enabled) {
      println 'Internet startup check disabled'
      return
    }

    long interval = setting('app.internet.check.intervalSeconds', 'APP_INTERNET_CHECK_INTERVAL', '5').toLong()
    long maxWaitSec = setting('app.internet.check.timeoutSeconds', 'APP_INTERNET_CHECK_TIMEOUT', '0').toLong()

    long start = System.currentTimeMillis()
    int attempt = 0

    while (!isInternetReachable()) {
      attempt++
      long waited = (System.currentTimeMillis() - start).intdiv(1000)

      if (maxWaitSec > 0 && waited >= maxWaitSec) {
        String msg = "Internet still not available after ${waited}s. Aborting startup."
        log.error(msg)
        System.err.println(msg)
        System.exit(1)
      }

      println "Waiting for internet connectivity (attempt ${attempt}, ${waited}s elapsed)..."
      try {
        Thread.sleep(interval * 1000)
      } catch (InterruptedException ie) {
        Thread.currentThread().interrupt()
        System.err.println('Interrupted while waiting for internet. Aborting startup.')
        System.exit(1)
      }
    }

    println attempt == 0 ?
      'Internet connectivity OK. Continuing startup.' :
      "Internet is back after ${attempt} failed attempt(s). Continuing startup."
  }

  /** Reads a setting from -D system property, then env var, then default. */
  private static String setting(String prop, String env, String d) {
    System.getProperty(prop) ?: System.getenv(env) ?: d
  }

  private static boolean isNginxReachable(String host, int port, int timeoutMs = 1500) {
    Socket s = new Socket()
    try {
      s.connect(new InetSocketAddress(host, port), timeoutMs)
      return true
    } catch (IOException ignored) {
      return false
    } finally {
      try {
        s.close()
      } catch (IOException ignored) {
      }
    }
  }

  /**
   * Polls nginx until it accepts connections, then returns so startup continues.
   * app.nginx.check.timeoutSeconds: 0 = wait forever (default), >0 = give up and exit(1).
   * app.nginx.check.intervalSeconds: delay between attempts (default 3).
   */
  private static void waitForNginx() {
    boolean enabled = setting('app.nginx.check.enabled', 'APP_NGINX_CHECK_ENABLED', 'true').toBoolean()
    if (!enabled) {
      println 'Nginx startup check disabled'
      return
    }

    String host = setting('app.nginx.check.host', 'APP_NGINX_CHECK_HOST', 'localhost')
    int port = setting('app.nginx.check.port', 'APP_NGINX_CHECK_PORT', '8080').toInteger()
    long interval = setting('app.nginx.check.intervalSeconds', 'APP_NGINX_CHECK_INTERVAL', '3').toLong()
    long maxWaitSec = setting('app.nginx.check.timeoutSeconds', 'APP_NGINX_CHECK_TIMEOUT', '0').toLong()

    long start = System.currentTimeMillis()
    int attempt = 0

    while (!isNginxReachable(host, port)) {
      attempt++
      long waited = (System.currentTimeMillis() - start).intdiv(1000)

      if (maxWaitSec > 0 && waited >= maxWaitSec) {
        String msg = "Nginx still not reachable on ${host}:${port} after ${waited}s. Aborting startup."
        log.error(msg)
        System.err.println(msg)
        System.exit(1)
      }

      // print every attempt to the console (ROOT logger is ERROR, so log.info would be hidden)
      println "Waiting for nginx on ${host}:${port} (attempt ${attempt}, ${waited}s elapsed)..."
      try {
        Thread.sleep(interval * 1000)
      } catch (InterruptedException ie) {
        Thread.currentThread().interrupt()
        System.err.println('Interrupted while waiting for nginx. Aborting startup.')
        System.exit(1)
      }
    }

    println "Nginx is reachable on ${host}:${port} after ${attempt} failed attempt(s). Continuing startup."
  }

  private static boolean isRabbitReachable(String host, int port, int timeoutMs = 1500) {
    Socket s = new Socket()
    try {
      s.connect(new InetSocketAddress(host, port), timeoutMs)
      return true
    } catch (IOException ignored) {
      return false
    } finally {
      try {
        s.close()
      } catch (IOException ignored) {
      }
    }
  }

  /**
   * Polls RabbitMQ's AMQP port until it accepts connections, then returns so startup continues.
   * app.rabbit.check.enabled:         true/false (default true)
   * app.rabbit.check.host:            default localhost
   * app.rabbit.check.port:            default 5672
   * app.rabbit.check.intervalSeconds: delay between attempts (default 3)
   * app.rabbit.check.timeoutSeconds:  0 = wait forever (default), >0 = give up and exit(1)
   */
  private static void waitForRabbit() {
    boolean enabled = setting('app.rabbit.check.enabled', 'APP_RABBIT_CHECK_ENABLED', 'true').toBoolean()
    if (!enabled) {
      println 'RabbitMQ startup check disabled'
      return
    }

    String host = setting('app.rabbit.check.host', 'APP_RABBIT_CHECK_HOST', 'localhost')
    int port = setting('app.rabbit.check.port', 'APP_RABBIT_CHECK_PORT', '5672').toInteger()
    long interval = setting('app.rabbit.check.intervalSeconds', 'APP_RABBIT_CHECK_INTERVAL', '3').toLong()
    long maxWaitSec = setting('app.rabbit.check.timeoutSeconds', 'APP_RABBIT_CHECK_TIMEOUT', '0').toLong()

    long start = System.currentTimeMillis()
    int attempt = 0

    while (!isRabbitReachable(host, port)) {
      attempt++
      long waited = (System.currentTimeMillis() - start).intdiv(1000)

      if (maxWaitSec > 0 && waited >= maxWaitSec) {
        String msg = "RabbitMQ still not reachable on ${host}:${port} after ${waited}s. Aborting startup."
        log.error(msg)
        System.err.println(msg)
        System.exit(1)
      }

      println "Waiting for RabbitMQ on ${host}:${port} (attempt ${attempt}, ${waited}s elapsed)..."
      try {
        Thread.sleep(interval * 1000)
      } catch (InterruptedException ie) {
        Thread.currentThread().interrupt()
        System.err.println('Interrupted while waiting for RabbitMQ. Aborting startup.')
        System.exit(1)
      }
    }

    println "RabbitMQ is reachable on ${host}:${port} after ${attempt} failed attempt(s). Continuing startup."
  }

  /**
   * Full AMQP health check using the Spring bean. Only valid after GrailsApp.run has returned,
   * because it needs the application context.
   */
  static void logRabbitStatus() {
    try {
      RabbitHealthService rabbit = ctx.getBean(RabbitHealthService)
      Map st = rabbit.status()
      println "RabbitMQ status: ${st}"
      if (st.status != 'UP') {
        println "WARNING: RabbitMQ is down; messaging features will be unavailable."
      }
    } catch (Exception e) {
      println "RabbitMQ status check failed: ${e.message}"
    }
  }

  static boolean isDbReachable() {
    String url = System.getenv('DB_URL') ?: 'jdbc:postgresql://localhost:5432/yakeenmm'
    String user = System.getenv('DB_USER') ?: 'postgres'
    String pass = System.getenv('DB_PASS') ?: 'fathiali34'
    try {
      Class.forName('org.postgresql.Driver')
      Properties props = new Properties()
      props.setProperty('user', user)
      props.setProperty('password', pass)
      props.setProperty('connectTimeout', '3')
      DriverManager.getConnection(url, props).withCloseable { true }
    } catch (Exception e) {
      println "DB connection check failed: ${e.message}"
      false
    }
  }

  static void startFallbackServer() {
    fallbackServer = HttpServer.create(new InetSocketAddress(FALLBACK_PORT), 0)
    fallbackServer.createContext('/') { exchange ->
      try {
        byte[] body = Application.classLoader
          .getResourceAsStream('static/db-down.html')?.bytes
        if (body == null) {
          body = "<h1>Service temporarily unavailable</h1>".bytes
        }
        exchange.responseHeaders.set('Content-Type', 'text/html')
        exchange.sendResponseHeaders(503, body.length)
        exchange.responseBody.withCloseable { it.write(body) }
      } catch (Exception e) {
        e.printStackTrace()
        String msg = "Internal error: ${e.message}"
        exchange.sendResponseHeaders(500, msg.bytes.length)
        exchange.responseBody.withCloseable { it.write(msg.bytes) }
      } finally {
        exchange.close()
      }
    }
    fallbackServer.start()
    println "Fallback HttpServer listening on port ${FALLBACK_PORT}"
  }

  static synchronized void stopFallbackServerIfRunning() {
    if (fallbackServer != null) {
      try {
        fallbackServer.stop(0)
        println "Fallback HttpServer stopped."
      } catch (Exception e) {
        println "Error stopping fallback server: ${e.message}"
      } finally {
        fallbackServer = null
      }
    }
  }

  static void scheduleRetries(String[] args) {
    retryExecutor = Executors.newSingleThreadScheduledExecutor()
    retryExecutor.scheduleAtFixedRate({
      println "Retrying DB connection..."
      if (isDbReachable()) {
        println "DB is back — starting Grails on its own port, then switching nginx."
        retryExecutor.shutdown()

        System.setProperty('server.port', GRAILS_PORT as String)
        ctx = GrailsApp.run(Application, args) // starts on 8082 while fallback still serves 8081
        logRabbitStatus()

        switchNginxUpstream('grails')     // instant, atomic — no dead window
        stopFallbackServerIfRunning()     // safe to stop now, nginx no longer routes to it
      }
    }, 8, 8, TimeUnit.SECONDS)
  }

  /**
   * Tells nginx which upstream to use, via a tiny config file nginx watches/reloads.
   * See nginx setup below for how this file is consumed.
   */
  static void switchNginxUpstream(String target) {
    File upstreamFile = new File('/usr/local/etc/nginx/upstream_target.conf')
    String upstreamName = (target == 'grails') ? 'grails_backend' : 'fallback_backend'
    upstreamFile.text = "set \$backend ${upstreamName};\n"
    ['/usr/local/bin/nginx', '-s', 'reload'].execute().waitFor()
    println "nginx switched to upstream: ${upstreamName}"
  }
}
