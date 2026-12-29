def log = new File(basedir, 'build.log').text
def classpath = new File(basedir, 'target/classpath.txt').text
assert !classpath.contains('commons-logging')
assert classpath.contains('commons-codec')
assert log.contains('Global exclusion org.example:never-there matched nothing in this build')
assert !log.contains('Global exclusion commons-logging:* matched nothing')
