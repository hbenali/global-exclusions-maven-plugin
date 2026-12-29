def log = new File(basedir, 'build.log').text
assert log.count('commons-logging:commons-logging:1.3.5 via commons-beanutils:commons-beanutils:1.11.0') == 1
