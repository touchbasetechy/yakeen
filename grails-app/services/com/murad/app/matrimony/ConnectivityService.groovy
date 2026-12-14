package com.murad.app.matrimony

import groovy.util.logging.Slf4j

import java.util.concurrent.Callable
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@Slf4j
class ConnectivityService {

  def grailsApplication

  // Extra hosts tried in parallel, so one blocked/failing host can't cause a false "offline"
  private static final List<String> FALLBACK_URLS = [
    'http://connectivitycheck.gstatic.com/generate_204',
    'https://www.cloudflare.com'
  ]

  private final Object lock = new Object()
  private volatile Map lastResult = [online: true, detail: 'not checked yet']
  private volatile long lastCheckedAt = 0L

  boolean isOnline() {
    return check().online as boolean
  }

  /** Cached result: [online: boolean, detail: String]. Online is cached longer than offline so recovery is seen fast. */
  Map check() {
    def cfg = grailsApplication.config
    long ttl = lastResult.online ?
      cfg.getProperty('connectivity.check.cacheOnlineMs', Long, 10000L) :
      cfg.getProperty('connectivity.check.cacheOfflineMs', Long, 2000L)

    if (System.currentTimeMillis() - lastCheckedAt < ttl) {
      return lastResult
    }

    synchronized (lock) {
      if (System.currentTimeMillis() - lastCheckedAt < ttl) {
        return lastResult
      }
      lastResult = probeAll()
      lastCheckedAt = System.currentTimeMillis()
      return lastResult
    }
  }

  private Map probeAll() {
    def cfg = grailsApplication.config
    String primary = cfg.getProperty('connectivity.check.url', String, 'https://www.google.com')
    int timeout = cfg.getProperty('connectivity.check.timeout', Integer, 3000)
    List<String> urls = ([primary] + FALLBACK_URLS).unique()

    ExecutorService pool = Executors.newFixedThreadPool(urls.size())
    try {
      List<Callable<String>> tasks = urls.collect { String u ->
        ({ -> ping(u, timeout); return u } as Callable<String>)
      }
      // first host that answers wins; throws if all fail
      String winner = pool.invokeAny(tasks, timeout + 1000L, TimeUnit.MILLISECONDS)
      return [online: true, detail: "reached ${winner}".toString()]
    } catch (Exception e) {
      Throwable c = e.cause ?: e
      String detail = "${c.class.simpleName}: ${c.message}".toString()
      log.warn("Internet connectivity check failed: ${detail}")
      return [online: false, detail: detail]
    } finally {
      pool.shutdownNow()
    }
  }

  private void ping(String u, int timeout) {
    HttpURLConnection connection = null
    try {
      connection = (HttpURLConnection) new URL(u).openConnection()
      connection.setRequestMethod('HEAD')
      connection.setConnectTimeout(timeout)
      connection.setReadTimeout(timeout)
      connection.setInstanceFollowRedirects(false)
      connection.setUseCaches(false)

      int code = connection.responseCode
      // any HTTP answer below 500 proves the internet is reachable (some hosts reject HEAD with 405)
      if (code <= 0 || code >= 500) {
        throw new IOException("HTTP ${code} from ${u}")
      }
    } finally {
      connection?.disconnect()
    }
  }
}
