def log = new File(basedir, 'build.log').text
assert log.contains('excluding commons-logging:commons-logging:1.2 via org.apache.httpcomponents:httpclient:4.5.14')
assert log.contains('excluding commons-logging:commons-logging:1.3.5 via commons-beanutils:commons-beanutils:1.11.0')
