def log = new File(basedir, 'build.log').text
def classpath = new File(basedir, 'app/target/classpath.txt').text
assert classpath.contains('httpclient')
assert !classpath.contains('commons-codec') : "the child's ban was ignored"
assert !classpath.contains('commons-logging') : "the parent's ban was replaced"
