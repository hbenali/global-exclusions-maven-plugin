def log = new File(basedir, 'build.log').text
assert log.contains('Banned dependencies found')
assert log.contains('commons-logging:commons-logging:1.2 via org.apache.httpcomponents:httpclient:4.5.14')
assert log.contains('commons-logging:commons-logging:1.2 via commons-beanutils:commons-beanutils:1.9.4')
assert !log.contains('excluding commons-logging')
