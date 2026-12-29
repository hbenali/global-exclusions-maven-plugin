def log = new File(basedir, 'build.log').text
assert log.contains('com.mysql:mysql-connector-j:8.0.33, reached by a direct declaration')
