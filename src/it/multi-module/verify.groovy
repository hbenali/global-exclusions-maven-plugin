def log = new File(basedir, 'build.log').text
['lib', 'app'].each { module ->
    def classpath = new File(basedir, "$module/target/classpath.txt").text
    assert classpath.contains('httpclient') : "$module lost httpclient"
    assert !classpath.contains('commons-logging') : "$module still has commons-logging"
}
assert log.contains('lib: excluding commons-logging:commons-logging:1.2 via org.apache.httpcomponents:httpclient:4.5.14')
assert log.contains('app: excluding commons-logging:commons-logging:1.2 via it.multimodule:lib:1.0 > org.apache.httpcomponents:httpclient:4.5.14')
assert !log.contains('matched nothing')
// Documented limit: the published POM is the original one, consumers do not inherit the ban.
def installed = new File(localRepositoryPath, 'it/multimodule/lib/1.0/lib-1.0.pom').text
assert installed.contains('httpclient')
assert !installed.contains('<exclusion>')
