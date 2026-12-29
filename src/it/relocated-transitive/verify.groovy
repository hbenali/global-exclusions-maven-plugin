def log = new File(basedir, 'build.log').text
assert !new File(basedir, 'app/target/classpath.txt').text.contains('mysql-connector')
assert log.contains('app: excluding com.mysql:mysql-connector-j:8.0.33 via it.relocatedtransitive:lib:1.0')
assert !log.contains('matched nothing')
