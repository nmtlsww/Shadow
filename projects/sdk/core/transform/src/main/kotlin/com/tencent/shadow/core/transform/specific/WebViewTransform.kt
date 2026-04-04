/*
 * Tencent is pleased to support the open source community by making Tencent Shadow available.
 * Copyright (C) 2019 THL A29 Limited, a Tencent company.  All rights reserved.
 *
 * Licensed under the BSD 3-Clause License (the "License"); you may not use
 * this file except in compliance with the License. You may obtain a copy of
 * the License at
 *
 *     https://opensource.org/licenses/BSD-3-Clause
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 */

package com.tencent.shadow.core.transform.specific

import com.tencent.shadow.core.transform_kit.SpecificTransform
import com.tencent.shadow.core.transform_kit.TransformStep
import javassist.CtClass
import javassist.EnhancedCodeConverter
import javassist.NotFoundException
import javassist.bytecode.MethodInfo
import javassist.bytecode.Opcode

class WebViewTransform : SpecificTransform() {
    companion object {
        const val AndroidWebViewClassname = "android.webkit.WebView"
        const val ShadowWebViewClassname = "com.tencent.shadow.core.runtime.ShadowWebView"
    }

    val codeConverter = EnhancedCodeConverter()
    override fun setup(allInputClass: Set<CtClass>) {
        codeConverter.replaceNew(
            mClassPool[AndroidWebViewClassname],
            mClassPool[ShadowWebViewClassname]
        )

        newStep(object : TransformStep {
            override fun filter(allInputClass: Set<CtClass>) =
                allInputClass.filter { ctClass ->
                    try {
                        ctClass.superclass.name == AndroidWebViewClassname
                    } catch (e: NotFoundException) {
                        false
                    }
                }.toSet()

            override fun transform(ctClass: CtClass) {
                if (ctClass.superclass.name == AndroidWebViewClassname) {
                    ctClass.classFile.superclass = ShadowWebViewClassname
                }
            }
        })

        newStep(object : TransformStep {
            override fun filter(allInputClass: Set<CtClass>) =
                filterRefClasses(allInputClass, listOf(AndroidWebViewClassname))
                    .filter { ctClass -> containsNewWebView(ctClass) }
                    .toSet()

            override fun transform(ctClass: CtClass) {
                try {
                    ctClass.instrument(codeConverter)
                } catch (e: Exception) {
                    System.err.println("处理" + ctClass.name + "时出错")
                    throw e
                }
            }
        })
    }

    private fun containsNewWebView(ctClass: CtClass): Boolean {
        for (methodInfo in ctClass.classFile2.methods) {
            methodInfo as MethodInfo
            val codeAttribute = methodInfo.codeAttribute ?: continue
            val constPool = methodInfo.constPool
            val iterator = codeAttribute.iterator()
            while (iterator.hasNext()) {
                val pos = iterator.next()
                if (iterator.byteAt(pos) == Opcode.NEW) {
                    val index = iterator.u16bitAt(pos + 1)
                    if (constPool.getClassInfo(index) == AndroidWebViewClassname) {
                        return true
                    }
                }
            }
        }
        return false
    }
}
