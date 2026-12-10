import unittest
from verify_8054_smali_roundtrip import canonical

METHOD='''.method public route()V
    .locals 1
    const-string v0, ":original"
    if-eqz v0, :original
    return-void
    :original
    invoke-static {v0}, Loriginal/Backend;->apply(Ljava/lang/String;)V
    return-void
.end method
'''
OTHER='.method public other()V\n    .locals 0\n    return-void\n.end method\n'


class RoundtripTest(unittest.TestCase):
    def test_only_equivalent_static_boolean_false_encoding_is_normalized(self):
        explicit='.field private static flag:Z = false\n'
        default='.field private static flag:Z\n'
        self.assertEqual(canonical(explicit),canonical(default))
        self.assertNotEqual(canonical(explicit.replace('false','true')),canonical(default))
        self.assertNotEqual(canonical(explicit.replace('static ','')),canonical(default.replace('static ','')))
        self.assertNotEqual(canonical(explicit.replace('private','public')),canonical(default))

    def test_packed_switch_payload_contains_references_not_duplicate_label_definitions(self):
        code=METHOD.replace('    return-void\n.end method','''    return-void
    :data
    .packed-switch 0x0
        :original
        :original
    .end packed-switch
.end method''')
        renamed=code.replace('v0, :original','v0, :cond_0').replace('    :original','    :cond_0')
        self.assertEqual(canonical(code),canonical(renamed))
        self.assertNotEqual(canonical(code),canonical(code.replace('        :original','        :data',1)))

    def test_only_format_method_order_and_equivalent_label_names_are_ignored(self):
        formatted=METHOD.replace('    :original','    :cond_0').replace('v0, :original','v0, :cond_0').replace('\n    ','\n\n    ')
        self.assertEqual(canonical(METHOD+OTHER),canonical(OTHER+formatted))
        self.assertIn('":original"',canonical(formatted))

    def test_instructions_registers_literals_metadata_and_control_flow_are_not_ignored(self):
        variants=[METHOD.replace('if-eqz','if-nez'),METHOD.replace('apply(','write('),
            METHOD.replace('{v0}','{p0}'),METHOD.replace('\":original\"','\":changed\"'),
            METHOD.replace('.locals 1','.locals 2'),METHOD.replace('    return-void\n    :original','    :original\n    return-void\n    :other'),
            METHOD.replace('    const-string','    .line 99\n    const-string')]
        for variant in variants:self.assertNotEqual(canonical(METHOD),canonical(variant))


if __name__=='__main__':unittest.main()
