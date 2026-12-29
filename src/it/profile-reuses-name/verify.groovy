def log = new File(basedir, 'build.log').text
def classpath = new File(basedir, 'target/classpath.txt').text
assert !classpath.contains('commons-logging') : 'the base ban was replaced by the profile'
assert !classpath.contains('commons-codec')
assert !classpath.contains('httpcore')
