def log = new File(basedir, 'build.log').text
// t:banned is only below lib:1, which loses to lib:2: it is not in the tree
assert !log.contains('Banned dependencies found')
