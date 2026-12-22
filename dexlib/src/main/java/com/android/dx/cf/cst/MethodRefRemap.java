/*
 * Copyright 2026 NineKey
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.dx.cf.cst;

import com.android.dx.rop.cst.CstNat;
import com.android.dx.rop.cst.CstType;
import com.android.dx.rop.type.Type;

/**
 * NineKey hook: lets the converter send calls to chosen methods to another class with a method
 * of the same name and descriptor (a static method in place of a static one). Unset, nothing
 * changes.
 */
public final class MethodRefRemap {
	/** Picks the class a method reference should point to. */
	public interface Rule {
		/**
		 * @param className internal name of the class the reference names, e.g. {@code java/lang/Thread}
		 * @return internal name of the class to use instead, or null to keep it
		 */
		String classFor(String className, String name, String descriptor);
	}

	private static volatile Rule rule;

	private MethodRefRemap() {}

	/** Sets the rule for the conversions that follow; null turns it off. */
	public static void setRule(Rule rule) {
		MethodRefRemap.rule = rule;
	}

	static CstType remap(CstType type, CstNat nat) {
		Rule r = rule;
		if (r == null) {
			return type;
		}
		Type classType = type.getClassType();
		if (classType.isArray()) {
			return type;
		}
		String to = r.classFor(classType.getClassName(),
				nat.getName().getString(), nat.getDescriptor().getString());
		return to == null ? type : new CstType(Type.internClassName(to));
	}
}
