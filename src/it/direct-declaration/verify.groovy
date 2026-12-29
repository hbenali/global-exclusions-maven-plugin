def log = new File(basedir, 'build.log').text
assert log.contains('direct-declaration declares commons-logging:commons-logging, banned by commons-logging:commons-logging')
