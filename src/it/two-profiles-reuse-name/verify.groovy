def classpath = new File(basedir, 'target/classpath.txt').text
assert classpath.contains('httpclient')
assert !classpath.contains('commons-logging') : "the first profile's ban was replaced"
assert !classpath.contains('commons-codec')
